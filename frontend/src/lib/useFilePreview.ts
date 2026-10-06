import { useEffect, useState } from 'react'

/** 고른 이미지 파일을 미리 보기 위한 주소(data URL). 파일을 비우면 없앤다. */
export function useFilePreview(file: File | undefined): string | undefined {
  const [preview, setPreview] = useState<{ file: File; url: string }>()
  useEffect(() => {
    if (!file) return
    let live = true
    const reader = new FileReader()
    reader.onload = () => {
      if (live && typeof reader.result === 'string') setPreview({ file, url: reader.result })
    }
    reader.readAsDataURL(file)
    return () => {
      live = false
    }
  }, [file])
  return preview && preview.file === file ? preview.url : undefined
}
