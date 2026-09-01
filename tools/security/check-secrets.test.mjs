import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { chmodSync, copyFileSync, existsSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { basename, dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import test from 'node:test';

const project=resolve(dirname(fileURLToPath(import.meta.url)),'../..');
const scanner=process.env.GITLEAKS_BIN||join(project,'.security-local','gitleaks-8.30.1',process.platform==='win32'?'gitleaks.exe':'gitleaks');
assert.ok(existsSync(scanner),'GITLEAKS_BIN에 공식 검사 실행 파일을 지정하세요.');

function fixture(run) {
  const base=mkdtempSync(join(tmpdir(),'called-shot-push-test-'));
  const repo=join(base,'source');
  const remote=join(base,'remote.git');
  mkdirSync(repo);
  const env={...process.env,GITLEAKS_BIN:scanner,GIT_CONFIG_NOSYSTEM:'1'};
  const git=(args,allowFailure=false)=>{
    const result=spawnSync('git',args,{cwd:repo,env,encoding:'utf8',windowsHide:true});
    if(!allowFailure)assert.equal(result.status,0,result.stderr);
    return result;
  };
  const put=(path,text)=>{mkdirSync(dirname(join(repo,path)),{recursive:true});writeFileSync(join(repo,path),text);};
  try {
    git(['init','--initial-branch=main']);
    git(['config','user.name','Publication guard test']);
    git(['config','user.email','guard@calledshot.test']);
    git(['config','commit.gpgsign','false']);
    for(const path of ['.gitignore','.gitleaks.toml','.githooks/pre-push','tools/security/check-secrets.mjs','backend/src/main/resources/application-local.yml','deploy/.env.example']){
      mkdirSync(dirname(join(repo,path)),{recursive:true});
      copyFileSync(join(project,path),join(repo,path));
    }
    chmodSync(join(repo,'.githooks/pre-push'),0o755);
    git(['config','core.hooksPath','.githooks']);
    git(['init','--bare',remote]);
    git(['remote','add','local-fixture',remote]);
    put('README.md','Clean publication fixture\n');
    git(['add','.']);
    git(['commit','-m','Clean fixture']);
    run({repo,remote,env,git,put});
  } finally {
    assert.equal(dirname(resolve(base)),resolve(tmpdir()));
    assert.ok(basename(base).startsWith('called-shot-push-test-'));
    rmSync(base,{recursive:true,force:true});
  }
}

test('실제 Git pre-push: 예제 설정은 통과하고 무시된 로컬 파일은 전송하지 않는다',()=>fixture(({repo,git,put})=>{
  put('backend/.env','KAKAO_REST_API_KEY='+randomBytes(16).toString('hex')+'\n');
  git(['add','.']);
  assert.equal(git(['ls-files','backend/.env']).stdout,'');
  const push=git(['push','local-fixture','main'],true);
  assert.equal(push.status,0,push.stderr);
}));

test('실제 Git pre-push: 테스트 파일에도 새로운 비밀값이 들어가면 전송을 막는다',()=>fixture(({git,put})=>{
  const path='backend/src/test/java/com/calledshot/global/security/JwtProviderTest.java';
  put(path,'class Canary { static final String SECRET = "'+randomBytes(32).toString('base64')+'"; }\n');
  git(['add',path]);
  git(['commit','-m','Synthetic credential fixture']);
  assert.notEqual(git(['push','local-fixture','main'],true).status,0);
  assert.notEqual(git(['ls-remote','--exit-code','local-fixture','refs/heads/main'],true).status,0);
}));

test('실제 Git pre-push: 강제로 커밋했다 삭제한 환경 파일도 이력에서 차단한다',()=>fixture(({git,put})=>{
  put('backend/.env','PRIVATE_RECORD=private fixture\n');
  git(['add','--force','backend/.env']);
  git(['commit','-m','Private file fixture']);
  git(['rm','backend/.env']);
  git(['commit','-m','Delete private fixture']);
  const push=git(['push','local-fixture','main'],true);
  assert.notEqual(push.status,0);
  assert.match(push.stderr,/공유하면 안 되는 파일/);
}));

test('실제 Git pre-push: 브랜치에 없는 커밋을 직접 지정해도 해당 커밋을 검사한다',()=>fixture(({git,put})=>{
  const clean=git(['rev-parse','HEAD']).stdout.trim();
  put('canary.js','export const KAKAO_REST_API_KEY="'+randomBytes(16).toString('hex')+'";\n');
  git(['add','canary.js']);
  git(['commit','-m','Unreferenced synthetic credential']);
  const secretCommit=git(['rev-parse','HEAD']).stdout.trim();
  // 테스트 소유 파일만 있는 임시 저장소에서 원래 깨끗한 커밋으로 이동한다.
  git(['switch','--detach',clean]);
  git(['branch','--force','main',clean]);
  assert.notEqual(git(['push','local-fixture',secretCommit+':refs/heads/outgoing'],true).status,0);
  assert.notEqual(git(['ls-remote','--exit-code','local-fixture','refs/heads/outgoing'],true).status,0);
}));

test('실제 Git pre-push: 검사 실행 파일이 없으면 전송을 허용하지 않는다',()=>fixture(({repo,env,git})=>{
  env.GITLEAKS_BIN=join(repo,'missing-scanner');
  assert.notEqual(git(['push','local-fixture','main'],true).status,0);
}));
