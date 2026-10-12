import { expect, test } from 'vitest'
import { composeHtml, emptyBlocks, insertImages, moveImage, parseHtml, removeImage, type Block } from '@/lib/postContent'

const shape = (blocks: Block[]) => blocks.map((b) => (b.kind === 'text' ? `T:${b.text}` : `I:${b.src}`))
const text = (blocks: Block[], value: string) => blocks.map((b) => (b.kind === 'text' ? { ...b, text: value } : b))

test('글 조각은 빈 줄로 나눈 문단은 p, 줄바꿈은 br 로, 사진은 그 자리에 둔다', () => {
  const blocks = parseHtml('<p>첫 줄<br>둘째 줄</p><p><img src="/uploads/post/a.jpg"></p><p>다음 문단</p>')
  expect(composeHtml(blocks)).toBe('<p>첫 줄<br>둘째 줄</p><p><img src="/uploads/post/a.jpg"></p><p>다음 문단</p>')
})

test('글자 속 꺾쇠·앰퍼샌드는 태그가 되지 않게 바꾼다', () => {
  expect(composeHtml(text(emptyBlocks(), '<b>굵게</b> & 끝'))).toBe('<p>&lt;b&gt;굵게&lt;/b&gt; &amp; 끝</p>')
})

test('저장된 HTML 을 순서대로 나누고, 사진 앞뒤에는 이어 쓸 글 조각을 둔다', () => {
  expect(shape(parseHtml('<p>a &amp; b</p><p><img src="/uploads/post/a.jpg"></p><p><img src="/uploads/post/b.jpg"></p>')))
    .toEqual(['T:a & b', 'I:/uploads/post/a.jpg', 'T:', 'I:/uploads/post/b.jpg', 'T:'])
})

test('커서 자리에서 글을 나누고 그 사이에 사진을 넣는다', () => {
  const blocks = text(emptyBlocks(), '첫 문단\n\n둘째 문단')
  const inserted = insertImages(blocks, ['/uploads/post/a.jpg'], { key: blocks[0].key, pos: '첫 문단'.length })
  expect(shape(inserted)).toEqual(['T:첫 문단', 'I:/uploads/post/a.jpg', 'T:둘째 문단'])
  expect(composeHtml(inserted)).toBe('<p>첫 문단</p><p><img src="/uploads/post/a.jpg"></p><p>둘째 문단</p>')
})

test('커서 자리를 모르면 맨 끝에 넣는다', () => {
  expect(shape(insertImages(text(emptyBlocks(), '글'), ['/uploads/post/a.jpg']))).toEqual(['T:글', 'I:/uploads/post/a.jpg', 'T:'])
})

test('사진은 앞뒤 사진과 자리를 바꾸고, 빼면 양옆 글 조각을 합친다', () => {
  const blocks = parseHtml('<p>가</p><p><img src="/uploads/post/a.jpg"></p><p>나</p><p><img src="/uploads/post/b.jpg"></p><p>다</p>')
  const b = blocks.find((x) => x.kind === 'image' && x.src.endsWith('b.jpg'))!
  expect(shape(moveImage(blocks, b.key, -1))).toEqual(['T:가', 'I:/uploads/post/b.jpg', 'T:나', 'I:/uploads/post/a.jpg', 'T:다'])
  expect(shape(removeImage(blocks, b.key))).toEqual(['T:가', 'I:/uploads/post/a.jpg', 'T:나\n\n다'])
})
