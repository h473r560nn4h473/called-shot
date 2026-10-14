import { OPERATOR_EMAIL, TERMS_EFFECTIVE } from '@/lib/terms'
import { Clause, Items, LegalPage } from '@/pages/legal/LegalDoc'

/** 약관 페이지와 동의 화면의 스크롤 상자가 함께 쓰는 본문 */
export function LocationTermsBody() {
  return (
    <>
      <Clause title="제1조 (목적)">
        <p>이 약관은 Called Shot(이하 "서비스")이 제공하는 위치기반서비스의 이용 조건을 정한다.</p>
      </Clause>
      <Clause title="제2조 (서비스 내용)">
        <Items>
          <li>현재 위치 근처의 가게와 품목을 골라 보여 준다(계시).</li>
          <li>가게까지의 거리를 보여 주고 지도에 내 위치를 표시한다.</li>
        </Items>
      </Clause>
      <Clause title="제3조 (요금)">
        <p>무료다.</p>
      </Clause>
      <Clause title="제4조 (이용과 동의)">
        <Items>
          <li>현재 위치는 이용자가 이 약관에 동의하고 브라우저에서 위치 접근을 허용할 때만 받는다.</li>
          <li>동의하지 않아도 주소나 장소 이름으로 기준 위치를 정해 같은 기능을 쓸 수 있다.</li>
          <li>회원은 가입할 때 동의하고 비회원은 현재 위치를 처음 쓸 때 동의한다.</li>
        </Items>
      </Clause>
      <Clause title="제5조 (개인위치정보의 이용과 보유)">
        <Items>
          <li>현재 위치 좌표는 근처 가게를 찾는 요청에만 쓰고 저장하지 않는다.</li>
          <li>위치 이용 사실 확인 자료(시각·회원 번호·뽑힌 가게·검색 반경. 좌표 없음)는 법에 따라 6개월 보관한 뒤 지운다.</li>
        </Items>
      </Clause>
      <Clause title="제6조 (제3자 제공)">
        <p>개인위치정보를 제3자에게 제공하지 않는다. 단 지도를 그릴 때 화면에 보이는 지도 영역이 지도 제공자(카카오)에게 전달된다.</p>
      </Clause>
      <Clause title="제7조 (동의 철회와 이용자의 권리)">
        <Items>
          <li>이용자는 언제든지 동의를 철회할 수 있다. 브라우저의 위치 권한을 끄거나 기기 저장소를 지우면 되고 회원은 소멸로 철회할 수 있다.</li>
          <li>이용자는 위치정보 이용 사실 확인 자료의 열람이나 고지를 요구할 수 있고 잘못된 내용은 정정을 요구할 수 있다. 연락처로 보내면 지체 없이 처리한다.</li>
        </Items>
      </Clause>
      <Clause title="제8조 (만 14세 미만)">
        <p>만 14세 미만은 이 서비스의 위치 기능을 쓸 수 없다.</p>
      </Clause>
      <Clause title="제9조 (위치정보관리책임자)">
        <p>운영자 / {OPERATOR_EMAIL}</p>
      </Clause>
      <Clause title="제10조 (책임의 한계)">
        <p>위치는 브라우저와 기기가 주는 값이라 실제와 다를 수 있다. 운영자는 고의나 중대한 과실이 없으면 이로 생긴 손해를 책임지지 않는다.</p>
      </Clause>
      <Clause title="제11조 (분쟁 조정)">
        <p>위치정보와 관련한 분쟁은 방송통신위원회나 개인정보분쟁조정위원회에 조정을 신청할 수 있다.</p>
      </Clause>
    </>
  )
}

export default function LocationTermsPage() {
  return <LegalPage title="위치기반서비스 이용약관" effective={TERMS_EFFECTIVE}><LocationTermsBody /></LegalPage>
}
