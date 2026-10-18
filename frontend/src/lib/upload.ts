/** 서버가 받는 사진 한 장의 크기 상한. 고를 때 미리 알려 다 보낸 뒤에야 거절되지 않게 한다 */
export const MAX_IMAGE_BYTES = 10 * 1024 * 1024

export const TOO_LARGE_IMAGE = '사진은 한 장에 10MB 이하만 올릴 수 있어요.'

/** 크기 상한 안의 사진만 남기고 넘는 사진이 있었는지 알려 준다 */
export function withinSize(files: File[]): { ok: File[]; tooLarge: boolean } {
  const ok = files.filter((file) => file.size <= MAX_IMAGE_BYTES)
  return { ok, tooLarge: ok.length < files.length }
}
