/**
 * 글 본문은 글 조각과 사진을 차례대로 늘어놓은 블록으로 쓰고 보낼 때 서버가 받아들이는 HTML(p·br·img)로 바꾼다.
 * 글 조각 안에서는 빈 줄로 문단을 나누고 줄바꿈으로 br 을 나눈다.
 * 서버가 한 번 더 걸러 내지만 글자 속 꺾쇠는 여기서 먼저 글자 그대로 남게 바꾼다.
 */
export type Block = { key: string; kind: 'text'; text: string } | { key: string; kind: 'image'; src: string }

let nextKey = 0
const key = () => `b${++nextKey}`
const textBlock = (text: string): Block => ({ key: key(), kind: 'text', text })

function escapeHtml(text: string) {
  return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;')
}

function paragraphsHtml(text: string) {
  return text
    .split(/\n\s*\n/)
    .map((p) => p.trim())
    .filter(Boolean)
    .map((p) => `<p>${p.split('\n').map(escapeHtml).join('<br>')}</p>`)
    .join('')
}

export function composeHtml(blocks: Block[]): string {
  return blocks.map((b) => (b.kind === 'text' ? paragraphsHtml(b.text) : `<p><img src="${escapeHtml(b.src)}"></p>`)).join('')
}

/** 글 조각이 사진 앞뒤에 늘 하나씩 있게 하고(빈 조각 허용) 붙은 글 조각은 하나로 합친다. 그래야 사진 사이에도 이어 쓸 수 있다. */
export function normalize(blocks: Block[]): Block[] {
  const out: Block[] = []
  for (const b of blocks) {
    const last = out[out.length - 1]
    if (b.kind === 'text' && last?.kind === 'text') {
      out[out.length - 1] = { ...last, text: [last.text.trimEnd(), b.text.trimStart()].filter(Boolean).join('\n\n') }
    }
    else {
      if (b.kind === 'image' && last?.kind !== 'text') out.push(textBlock(''))
      out.push(b)
    }
  }
  if (out[out.length - 1]?.kind !== 'text') out.push(textBlock(''))
  return out
}

/** 고칠 때: 저장된 HTML 을 순서 그대로 글 조각과 사진으로 나눈다. */
export function parseHtml(html: string): Block[] {
  const doc = new DOMParser().parseFromString(`<body>${html}</body>`, 'text/html')
  const blocks: Block[] = []
  for (const el of Array.from(doc.body.children)) {
    const images = Array.from(el.querySelectorAll('img'))
    const srcs = (el.tagName === 'IMG' ? [el as HTMLImageElement] : images).map((img) => img.getAttribute('src') ?? '').filter(Boolean)
    images.forEach((img) => img.remove())
    el.querySelectorAll('br').forEach((br) => br.replaceWith('\n'))
    const text = el.tagName === 'IMG' ? '' : (el.textContent ?? '').trim()
    if (text) blocks.push(textBlock(text))
    srcs.forEach((src) => blocks.push({ key: key(), kind: 'image', src }))
  }
  return normalize(blocks)
}

export const emptyBlocks = (): Block[] => [textBlock('')]

/** 글 조각의 커서 자리에서 글을 둘로 나누고 그 사이에 사진들을 넣는다. 자리를 모르면 맨 끝에 넣는다. */
export function insertImages(blocks: Block[], srcs: string[], at?: { key: string; pos: number }): Block[] {
  const images: Block[] = srcs.map((src) => ({ key: key(), kind: 'image', src }))
  const index = at ? blocks.findIndex((b) => b.key === at.key && b.kind === 'text') : -1
  if (index < 0) return normalize([...blocks, ...images])
  const target = blocks[index] as Extract<Block, { kind: 'text' }>
  const before = target.text.slice(0, at!.pos)
  const after = target.text.slice(at!.pos)
  return normalize([
    ...blocks.slice(0, index), { ...target, text: before.trimEnd() }, ...images, textBlock(after.trimStart()), ...blocks.slice(index + 1),
  ])
}

/** 사진을 앞뒤 사진 너머로 한 칸 옮긴다(사이의 글 조각은 그대로 둔다). */
export function moveImage(blocks: Block[], imageKey: string, direction: -1 | 1): Block[] {
  const images = blocks.filter((b) => b.kind === 'image')
  const from = images.findIndex((b) => b.key === imageKey)
  const to = from + direction
  if (from < 0 || to < 0 || to >= images.length) return blocks
  const swapped = [...images]
  ;[swapped[from], swapped[to]] = [swapped[to], swapped[from]]
  let i = 0
  return blocks.map((b) => (b.kind === 'image' ? swapped[i++] : b))
}

export function removeImage(blocks: Block[], imageKey: string): Block[] {
  return normalize(blocks.filter((b) => b.key !== imageKey))
}

export const imageCount = (blocks: Block[]) => blocks.filter((b) => b.kind === 'image').length
export const isEmpty = (blocks: Block[]) => blocks.every((b) => b.kind === 'text' && b.text.trim() === '')
