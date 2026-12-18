import type { ReactNode, Ref } from 'react'
import logo from '../../../assets/branding/scrollfact-logo.png'
import darkLogo from '../../../assets/branding/scrollfact-logo-dark.png'

type Props = { title: string; dark: boolean; children?: ReactNode; titleRef?: Ref<HTMLHeadingElement> }

export default function ReaderHeader({ title, dark, children, titleRef }: Props) {
  return <header className="app-header reader-tab-header">
    <div className="brand"><img className="brand-logo-svg" src={dark ? darkLogo : logo} alt="ScrollFact" />{title && <h2 className="reader-tab-title" ref={titleRef} tabIndex={titleRef ? -1 : undefined}>{title}</h2>}</div>
    {children && <div className="header-actions">{children}</div>}
  </header>
}
