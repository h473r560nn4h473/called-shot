import { OPERATOR_EMAIL, TERMS_EFFECTIVE } from '@/lib/terms'
import { Clause, Items, LegalPage, Rows } from '@/pages/legal/LegalDoc'

const HELD = [
  { name: '전자우편 가입', items: '전자우편·비밀번호(되돌릴 수 없게 바꿔 저장)·별명', keep: '소멸할 때까지' },
  { name: '외부 계정 점등', items: '카카오·네이버·구글의 회원 식별 번호. 네이버·구글은 연결을 끊을 때 쓰는 토큰(암호화해 저장)', keep: '소멸하거나 연동을 해제할 때까지' },
  { name: '선택', items: '대표 사진', keep: '바꾸거나 소멸할 때까지' },
  { name: '전자우편 인증', items: '전자우편·인증코드(되돌릴 수 없게 바꿔 저장)', keep: '1일' },
  { name: '점등 유지', items: '점등 토큰·브라우저 정보', keep: '14일. 소등·소멸하면 바로' },
  { name: '서비스 이용', items: '서신·답신·후기(별점·내용·사진·방문일)·추천·신고 내용·품목 등록 신청(차림표 사진)·가게 제보', keep: '지울 때까지(소멸해도 게시물은 아래 설명대로 남음)' },
  { name: '확인용 사진', items: '후기 영수증·가게 제보 증거 사진(비공개)', keep: '처리 후 30일' },
  { name: '알림', items: '받은 알림', keep: '90일' },
  { name: '위치 이용 사실', items: '계시 시각·회원 번호(비회원은 없음)·뽑힌 가게·검색 반경. 좌표는 남기지 않음', keep: '6개월' },
  { name: '접속 기록', items: 'IP 주소·시각·요청 주소·브라우저 정보', keep: '보안과 오류 대응용. 저장 용량 한도를 넘으면 오래된 것부터 지움' },
]

const OUTSIDE = [
  { name: 'Google LLC (미국)', items: '인증 메일 발송(Gmail). 전자우편 주소와 메일 내용이 메일을 보낼 때 인터넷으로 전송된다.', keep: 'Google 정책을 따른다. 원하지 않으면 전자우편 가입 대신 외부 계정으로 점등할 수 있다' },
  { name: '카카오·네이버·Google', items: '외부 계정 점등과 소멸·연동 해제 때 연결 끊기. 회원 식별 번호 또는 연결 토큰', keep: '각 회사 정책을 따른다' },
  { name: '카카오', items: '주소·장소 이름을 좌표로 바꾸기·우편번호 검색·지도 표시. 입력한 주소·장소 이름과 지도를 그릴 때 화면에 보이는 지도 영역', keep: '카카오 정책을 따른다' },
  { name: 'Tailscale Inc. (미국)', items: '서버 접속 중계. 접속 IP 주소(통신 내용은 암호화되어 있어 볼 수 없다)', keep: 'Tailscale 정책을 따른다' },
]

/** 약관 페이지와 동의 화면의 스크롤 상자가 함께 쓰는 본문 */
export function PrivacyBody() {
  return (
    <>
      <p>Called Shot(이하 "서비스")은 개인정보 보호법과 위치정보의 보호 및 이용 등에 관한 법률을 지키며 이용자의 개인정보를 다음과 같이 처리한다.</p>
      <Clause title="1. 처리 목적">
        <p>회원 가입과 본인 확인·점등 유지·서비스 제공(계시·교신·후기·제보)·부정 이용 방지와 신고 처리·문의 응대에 쓴다. 목적이 바뀌면 미리 알리고 필요하면 다시 동의를 받는다.</p>
      </Clause>
      <Clause title="2. 처리하는 항목과 보유 기간">
        <Rows rows={HELD} />
        <p>현재 위치 좌표는 근처 가게를 찾는 요청에만 쓰고 저장하지 않는다. 직접 입력한 주소·장소 이름도 좌표로 바꾸는 데만 쓰고 서버에 남기지 않는다.</p>
        <p>소멸하면 위 정보를 바로 지운다. 단 올린 게시물은 남고 작성자는 "탈퇴회원#번호"로 보인다.</p>
      </Clause>
      <Clause title="3. 제3자 제공">
        <p>개인정보를 제3자에게 제공하지 않는다. 법령에 따라 수사기관 등이 요구하는 경우는 예외로 한다.</p>
      </Clause>
      <Clause title="4. 외부 서비스 이용과 국외 이전">
        <Rows rows={OUTSIDE} />
        <p>서버와 데이터베이스는 운영자가 국내에서 직접 관리한다.</p>
      </Clause>
      <Clause title="5. 파기">
        <p>보유 기간이 지나거나 목적을 이루면 지체 없이 지운다. 전자 파일은 되살릴 수 없는 방법으로 지운다.</p>
      </Clause>
      <Clause title="6. 이용자의 권리">
        <p>이용자는 언제든지 자기 개인정보를 열람·정정·삭제하거나 처리 정지를 요구할 수 있다. 별명·대표 사진·비밀번호·외부 계정 연동은 성좌 화면에서 바로 바꾸고 소멸로 삭제할 수 있다. 그 밖의 요구는 아래 연락처로 보내면 지체 없이 처리한다.</p>
      </Clause>
      <Clause title="7. 만 14세 미만">
        <p>만 14세 미만은 가입할 수 없고 현재 위치 기능도 쓸 수 없다.</p>
      </Clause>
      <Clause title="8. 안전성 확보 조치">
        <Items ordered={false}>
          <li>비밀번호와 인증코드는 되돌릴 수 없는 방식으로 바꿔 저장한다. 외부 연결 토큰은 암호화해 저장한다.</li>
          <li>모든 통신은 HTTPS로 암호화한다.</li>
          <li>관리자 계정은 서버에서만 만들고 바꿀 수 있다.</li>
          <li>영수증·증거 사진은 공개하지 않고 처리 후 30일이 지나면 지운다.</li>
        </Items>
      </Clause>
      <Clause title="9. 쿠키와 기기 저장소">
        <Items ordered={false}>
          <li><code>refresh_token</code>: 점등을 유지한다(14일. 스크립트로 읽을 수 없음).</li>
          <li><code>oauth2_auth_request</code>: 외부 계정 점등 중에만 잠깐 쓴다.</li>
          <li>기기 저장소(브라우저): 직접 고른 기준 위치·계시 범위·위치 이용 동의를 그 기기에만 기억한다.</li>
          <li>광고나 분석을 위한 쿠키와 추적 도구는 쓰지 않는다. 브라우저에서 쿠키를 막으면 점등할 수 없다.</li>
        </Items>
      </Clause>
      <Clause title="10. 위치정보 처리">
        <Items ordered={false}>
          <li>목적: 현재 위치 근처의 가게를 찾고 지도에 내 위치를 보여 준다.</li>
          <li>항목: 브라우저가 주는 현재 위치(위도·경도). 이용자가 동의하고 브라우저에서 허용할 때만 받는다.</li>
          <li>보유: 좌표는 저장하지 않는다. 위치 이용 사실 확인 자료(계시 기록)는 6개월 보관 후 지운다.</li>
          <li>제3자 제공: 하지 않는다.</li>
          <li>자세한 내용은 위치기반서비스 이용약관을 따른다.</li>
        </Items>
      </Clause>
      <Clause title="11. 개인정보 보호책임자·위치정보관리책임자">
        <p>운영자 / {OPERATOR_EMAIL}</p>
      </Clause>
      <Clause title="12. 권익 침해 구제">
        <p>아래 기관에 분쟁 해결이나 상담을 신청할 수 있다.</p>
        <Items ordered={false}>
          <li>개인정보분쟁조정위원회: 1833-6972 (www.kopico.go.kr)</li>
          <li>개인정보침해신고센터: 118 (privacy.kisa.or.kr)</li>
          <li>대검찰청: 1301 (www.spo.go.kr)</li>
          <li>경찰청: 182 (ecrm.police.go.kr)</li>
        </Items>
      </Clause>
      <Clause title="13. 변경">
        <p>이 방침을 바꾸면 시행 7일 전부터 교신 공지로 알린다.</p>
      </Clause>
    </>
  )
}

export default function PrivacyPage() {
  return <LegalPage title="개인정보처리방침" effective={TERMS_EFFECTIVE}><PrivacyBody /></LegalPage>
}
