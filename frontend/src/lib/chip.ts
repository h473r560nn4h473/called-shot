/** 작은 칸 모양. 칩이 아닌 단추도 칩과 같아 보이게 할 때 쓴다. 선택되면 보라. */
export function chipClass(selected = false, className = '') {
  return `rounded-md border px-2.5 py-1.5 text-xs transition ${selected ? 'border-[#8f7cf0] bg-violet/35 text-white' : 'border-line text-muted'} ${className}`
}
