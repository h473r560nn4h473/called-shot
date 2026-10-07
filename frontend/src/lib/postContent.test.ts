import { expect, test } from 'vitest'
import { composeHtml, splitHtml } from '@/lib/postContent'

test('빈 줄로 나눈 문단은 p, 줄바꿈은 br 로 만들고 사진은 뒤에 붙인다', () => {
  expect(composeHtml('첫 줄\n둘째 줄\n\n다음 문단', ['/uploads/post/a.jpg']))
    .toBe('<p>첫 줄<br>둘째 줄</p><p>다음 문단</p><p><img src="/uploads/post/a.jpg"></p>')
})

test('글자 속 꺾쇠·앰퍼샌드는 태그가 되지 않게 바꾼다', () => {
  expect(composeHtml('<b>굵게</b> & 끝', [])).toBe('<p>&lt;b&gt;굵게&lt;/b&gt; &amp; 끝</p>')
})

test('저장된 HTML 을 다시 글자와 사진으로 나눈다', () => {
  expect(splitHtml('<p>첫 줄<br>둘째 줄</p><p>a &amp; b</p><p><img src="/uploads/post/a.jpg"></p>'))
    .toEqual({ text: '첫 줄\n둘째 줄\n\na & b', images: ['/uploads/post/a.jpg'] })
})
