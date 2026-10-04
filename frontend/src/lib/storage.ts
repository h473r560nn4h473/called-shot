/** 브라우저 저장소 읽기·쓰기. 사생활 보호 모드 등에서 막혀도 화면은 그대로 돌아가게 오류를 삼킨다. */
export function loadJson<T>(key: string): T | undefined {
  try {
    const raw = localStorage.getItem(key)
    return raw === null ? undefined : (JSON.parse(raw) as T)
  }
  catch {
    return undefined
  }
}

export function saveJson(key: string, value: unknown) {
  try {
    if (value === undefined) localStorage.removeItem(key)
    else localStorage.setItem(key, JSON.stringify(value))
  }
  catch {
    // 저장하지 못해도 이번 화면에서는 쓸 수 있다
  }
}
