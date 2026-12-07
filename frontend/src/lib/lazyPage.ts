import type { ComponentType } from 'react'

const RELOADED_AT = 'calledshot.page-reload'
/** 이 시간 안에 또 못 받으면 새로 고쳐도 안 되는 것으로 보고 오류 화면을 띄운다 */
const RELOAD_WINDOW_MS = 10_000

/** 화면 파일을 못 받았을 때 하는 일. 테스트에서 바꿔 끼운다 */
export const pageReload = {
  now: () => Date.now(),
  reload: () => window.location.reload(),
}

function reloadedRecently(): boolean {
  try {
    const at = Number(sessionStorage.getItem(RELOADED_AT))
    return at > 0 && pageReload.now() - at < RELOAD_WINDOW_MS
  }
  catch {
    return true
  }
}

function markReloaded() {
  try {
    sessionStorage.setItem(RELOADED_AT, String(pageReload.now()))
  }
  catch {
    // 저장소가 막힌 기기는 reloadedRecently 가 먼저 막는다
  }
}

/**
 * 화면을 열 때 그 화면 파일만 따로 받는 라우트 lazy 함수를 만든다. name 을 주면 그 이름으로 내보낸 화면을 쓴다.
 * 새로 배포하면 예전 화면 파일이 사라져서 열어 둔 탭은 다음 화면을 받지 못한다. 그때는 한 번만 새로 고쳐 새 파일을 받는다.
 */
export function lazyPage<M extends Record<string, unknown>>(load: () => Promise<M>, name: keyof M = 'default') {
  return async () => {
    try {
      return { Component: (await load())[name] as ComponentType }
    }
    catch (error) {
      if (reloadedRecently()) throw error
      markReloaded()
      pageReload.reload()
      // 새로 고치는 동안 오류 화면이 잠깐 보이지 않게 끝나지 않고 기다린다
      return new Promise<never>(() => {})
    }
  }
}
