/** 서버와 같은 규칙(SignupRequest 등). 보내기 전에 미리 알려 주려고 같은 식을 쓴다. */
export const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)[\x21-\x7E]{8,64}$/
export const PASSWORD_RULE = '공백 없이 8~64자, 영문과 숫자를 모두 포함해 주세요(특수문자 가능).'

export const NICKNAME_PATTERN = /^[가-힣a-zA-Z0-9]{2,12}$/
export const NICKNAME_RULE = '2~12자의 한글, 영문, 숫자만 쓸 수 있어요.'

export function passwordError(password: string): string | undefined {
  return PASSWORD_PATTERN.test(password) ? undefined : PASSWORD_RULE
}

/** 새 비밀번호를 한 번 더 받아 오타로 잘못 정하지 않게 한다(서버로는 보내지 않는다). */
export function confirmError(password: string, confirm: string): string | undefined {
  return password === confirm ? undefined : '비밀번호가 서로 달라요.'
}

export function nicknameError(nickname: string): string | undefined {
  return NICKNAME_PATTERN.test(nickname) ? undefined : NICKNAME_RULE
}

export const SOCIAL_PROVIDERS = [
  { id: 'kakao', label: '카카오' },
  { id: 'naver', label: '네이버' },
  { id: 'google', label: '구글' },
] as const

export function providerLabel(id: string): string {
  return SOCIAL_PROVIDERS.find((p) => p.id === id)?.label ?? id
}
