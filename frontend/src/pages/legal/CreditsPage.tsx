import { Clause, Items, LegalPage } from '@/pages/legal/LegalDoc'

const OPEN_SOURCE = [
  ['React · React DOM', 'MIT'],
  ['React Router', 'MIT'],
  ['TanStack Query', 'MIT'],
  ['Axios', 'MIT'],
  ['Tailwind CSS', 'MIT'],
  ['Fontsource', 'MIT'],
  ['Spring Boot · Spring Security · Spring Data JPA', 'Apache-2.0'],
  ['Hibernate ORM', 'Apache-2.0'],
  ['Flyway', 'Apache-2.0'],
  ['JJWT', 'Apache-2.0'],
  ['springdoc-openapi', 'Apache-2.0'],
  ['Caffeine', 'Apache-2.0'],
  ['Jackson', 'Apache-2.0'],
  ['Thumbnailator', 'MIT'],
  ['jsoup', 'MIT'],
  ['TwelveMonkeys ImageIO', 'BSD-3-Clause'],
  ['MariaDB Connector/J', 'LGPL-2.1'],
] as const

export default function CreditsPage() {
  return (
    <LegalPage title="출처와 오픈소스">
      <Clause title="데이터">
        <Items ordered={false}>
          <li>가게 정보: 공공데이터포털 소상공인시장진흥공단 상가(상권)정보를 가공해 쓴다. 회원 제보로 고친 부분이 있다.</li>
        </Items>
      </Clause>
      <Clause title="외부 서비스">
        <Items ordered={false}>
          <li>지도·장소 검색·좌표 변환: 카카오 지도 API·카카오 로컬 API</li>
          <li>우편번호 검색: 카카오 우편번호 서비스</li>
          <li>외부 계정 점등: 카카오·네이버·Google</li>
        </Items>
      </Clause>
      <Clause title="글꼴">
        <Items ordered={false}>
          <li>Noto Sans KR (SIL Open Font License 1.1)</li>
          <li>Orbitron (SIL Open Font License 1.1)</li>
        </Items>
      </Clause>
      <Clause title="오픈소스">
        <p>화면과 서버는 아래 오픈소스로 만들었다. 각 라이선스 원문은 해당 프로젝트에서 볼 수 있다.</p>
        <Items ordered={false}>
          {OPEN_SOURCE.map(([name, license]) => <li key={name}>{name} ({license})</li>)}
        </Items>
      </Clause>
    </LegalPage>
  )
}
