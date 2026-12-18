/** Presentation replay is restricted to this exact public article, never a global fallback. */
export const PREPARED_SERVER = 'http://127.0.0.1:8088'
export function isPreparedArticle(value: string): boolean {
  try {
    const url = new URL(value)
    return url.origin === 'https://n.news.naver.com' && !url.username && !url.password && url.pathname === '/article/056/0012310537'
  } catch { return false }
}
export function articleServer(base: string, article: string): string {
  return isPreparedArticle(article) ? PREPARED_SERVER : base
}
