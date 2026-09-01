import { spawnSync } from 'node:child_process';
import { chmodSync } from 'node:fs';
import { join } from 'node:path';

const git = args => spawnSync('git',args,{encoding:'utf8',windowsHide:true});
const rootResult=git(['rev-parse','--show-toplevel']);
if(rootResult.status!==0)throw new Error('Git 저장소 안에서 실행하세요.');
process.chdir(rootResult.stdout.trim());
const current=git(['config','--get','core.hooksPath']);
if(current.status!==0&&current.status!==1)throw new Error('기존 Git hook 설정을 읽지 못했습니다.');
if(current.status===0&&current.stdout.trim()!=='.githooks')throw new Error('다른 Git hook 설정이 있어 자동으로 바꾸지 않습니다. 기존 hook에 보안 검사를 연결하세요.');
chmodSync(join('.githooks','pre-push'),0o755);
const result=git(['config','--local','core.hooksPath','.githooks']);
if(result.status!==0)throw new Error('업로드 전 검사 설치에 실패했습니다.');
console.log('로컬 pre-push 비밀정보 검사를 설치했습니다.');
