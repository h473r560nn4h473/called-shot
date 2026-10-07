/**
 * 글 본문은 글자(빈 줄로 문단 구분)와 사진 목록으로 쓰고 보낼 때 서버가 받아들이는 HTML(p·br·img)로 바꾼다.
 * 서버가 한 번 더 걸러 내지만 글자 속 꺾쇠는 여기서 먼저 글자 그대로 남게 바꾼다.
 */
function escapeHtml(text: string) {
  return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;')
}

export function composeHtml(text: string, images: string[]): string {
  const paragraphs = text
    .split(/\n\s*\n/)
    .map((p) => p.trim())
    .filter(Boolean)
    .map((p) => `<p>${p.split('\n').map(escapeHtml).join('<br>')}</p>`)
  return paragraphs.join('') + images.map((src) => `<p><img src="${escapeHtml(src)}"></p>`).join('')
}

/** 고칠 때: 저장된 HTML 을 다시 글자와 사진 주소로 나눈다. */
export function splitHtml(html: string): { text: string; images: string[] } {
  const doc = new DOMParser().parseFromString(`<body>${html}</body>`, 'text/html')
  const images = Array.from(doc.body.querySelectorAll('img')).map((img) => img.getAttribute('src') ?? '').filter(Boolean)
  doc.body.querySelectorAll('img').forEach((img) => img.remove())
  doc.body.querySelectorAll('br').forEach((br) => br.replaceWith('\n'))
  const blocks = Array.from(doc.body.children).map((el) => (el.textContent ?? '').trim()).filter(Boolean)
  return { text: blocks.join('\n\n'), images }
}
