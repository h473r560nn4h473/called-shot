import { spawnSync } from 'node:child_process';
import { copyFileSync, existsSync, lstatSync, mkdirSync, mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { basename, dirname, isAbsolute, join, resolve } from 'node:path';

function git(args) {
  const result = spawnSync('git', args, { encoding:'utf8', windowsHide:true, maxBuffer:64*1024*1024 });
  if (result.error || result.status !== 0) throw new Error('Git 검사 대상을 읽지 못했습니다.');
  return result.stdout;
}

function forbidden(path) {
  if (path.endsWith('/.env.example') || path === '.env.example') return false;
  if (/(^|\/)\.env(?:\.|$)|\.env$|\.(?:pem|key|p12|pfx|jks|keystore)$/i.test(path)) return true;
  if (/(^|\/)(?:uploads|uploads-private|backups|dumps|db-data|node_modules|build|dist|coverage)(\/|$)/i.test(path)) return true;
  if (/^(?:tools\/menu-bootstrap|\.security-local)(\/|$)/.test(path)) return true;
  if (/\.(?:log|dump|sqlite3?|db|db-shm|db-wal|bak|backup)(?:\.gz)?$/i.test(path)) return true;
  if (/\.sql(?:\.(?:gz|zip))?$/i.test(path) && !/^backend\/src\/main\/resources\/db\/(?:migration|seed)\/[^/]+\.sql$/.test(path)) return true;
  return false;
}

function runScanner(binary, args) {
  // 비밀값을 터미널이나 CI 로그에 출력하지 않는다. 검사 실패도 업로드를 막는다.
  const result = spawnSync(binary, args, { stdio:'inherit', windowsHide:true });
  if (result.error || result.status !== 0) throw new Error('비밀값 검사에 실패했습니다. 내용을 확인한 뒤 다시 실행하세요.');
}

let snapshot;
try {
  const root = git(['rev-parse','--show-toplevel']).trim();
  process.chdir(root);
  const filesOnly = process.argv.includes('--files-only');
  const pushed = [];
  if (process.argv.includes('--pre-push')) {
    for (const line of readFileSync(0,'utf8').trim().split(/\r?\n/).filter(Boolean)) {
      const fields=line.split(/\s+/);
      if(fields.length!==4||! /^[0-9a-f]{40,64}$/i.test(fields[1])) throw new Error('업로드할 커밋 정보를 읽지 못했습니다.');
      if(!/^0+$/.test(fields[1]))pushed.push(fields[1]);
    }
  }
  const files = [...new Set(git(['ls-files','--cached','--others','--exclude-standard','-z']).split('\0').filter(Boolean))];
  const historyPaths = filesOnly ? [] : git(['rev-list','--objects','--all',...pushed]).split(/\r?\n/).map(line=>line.replace(/^[0-9a-f]+ ?/, '')).filter(Boolean);
  const rejected = [...new Set([...files,...historyPaths].filter(forbidden))];
  if (rejected.length) throw new Error('공유하면 안 되는 파일이 Git 추적 대상 또는 커밋 이력에 있습니다:\n'+rejected.join('\n'));

  const localBinary = join(root,'.security-local','gitleaks-8.30.1',process.platform==='win32'?'gitleaks.exe':'gitleaks');
  const binary = process.env.GITLEAKS_BIN || (existsSync(localBinary) ? localBinary : 'gitleaks');
  const config = join(root,'.gitleaks.toml');
  if (!existsSync(config)) throw new Error('.gitleaks.toml 설정이 필요합니다.');
  // 병합 커밋 자체에서 추가된 값도 빠뜨리지 않는다.
  if (!filesOnly) runScanner(binary,['git',root,'--config',config,`--log-opts=--all --full-history --diff-merges=first-parent ${pushed.join(' ')}`.trim(),'--redact=100','--no-banner','--no-color']);

  // Git에 포함될 파일만 복사한다. 무시된 .env·업로드·수집 자료는 검사/전송 대상이 아니다.
  snapshot = mkdtempSync(join(tmpdir(),'called-shot-secret-scan-'));
  for (const path of files) {
    if (isAbsolute(path) || path.split(/[\\/]/).includes('..')) throw new Error('잘못된 Git 파일 경로입니다.');
    const source = join(root,path);
    if (!existsSync(source)) continue; // 삭제된 파일은 커밋 이력 검사에서 확인한다.
    if (!lstatSync(source).isFile()) throw new Error('일반 파일이 아닌 Git 항목은 직접 확인이 필요합니다: '+path);
    const destination = join(snapshot,path);
    mkdirSync(dirname(destination),{recursive:true});
    copyFileSync(source,destination);
  }
  runScanner(binary,['dir',snapshot,'--config',config,'--redact=100','--no-banner','--no-color']);
  console.log(`공유 전 검사 통과: ${files.length}개 파일${filesOnly?'':' 및 전체 커밋 이력'}`);
} catch (error) {
  console.error(error.message);
  console.error('Gitleaks가 없으면 공식 배포본을 설치하거나 GITLEAKS_BIN에 실행 파일 경로를 지정하세요.');
  process.exitCode = 1;
} finally {
  if (snapshot) {
    const safeSnapshot = resolve(snapshot);
    if (dirname(safeSnapshot) !== resolve(tmpdir()) || !basename(safeSnapshot).startsWith('called-shot-secret-scan-')) throw new Error('임시 검사 경로 검증 실패');
    rmSync(safeSnapshot,{recursive:true,force:true});
  }
}
