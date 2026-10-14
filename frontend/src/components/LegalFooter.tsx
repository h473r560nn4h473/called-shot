import { Link } from 'react-router'
import { LEGAL_LINKS } from '@/lib/terms'

/** 모든 화면 맨 아래의 약관 링크 */
export default function LegalFooter() {
  return (
    <footer className="px-4 pt-10 pb-4 text-center text-[11.5px] text-muted/80">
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
