import { Link } from 'react-router'
import { LEGAL_LINKS } from '@/lib/terms'

/** 모든 화면 맨 아래의 약관 링크. className 으로 놓는 자리를 바꾼다(계시 화면은 화면 아래에 겹쳐 둔다) */
export default function LegalFooter({ className = 'px-4 pt-10 pb-4' }: { className?: string }) {
  return (
    <footer className={`text-center text-[11.5px] text-muted/80 ${className}`}>
      <nav aria-label="약관과 방침" className="flex flex-wrap justify-center gap-x-1.5 gap-y-1">
        {LEGAL_LINKS.map((link, i) => (
          <span key={link.to} className="flex items-center gap-1.5">
            {i > 0 && <span aria-hidden="true">·</span>}
            <Link to={link.to}>{link.label}</Link>
          </span>
        ))}
      </nav>
    </footer>
  )
}
