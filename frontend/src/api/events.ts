/** Incremental SSE decoding; comments are heartbeats, not JSON or generated text. */
export async function* analysisEvents(response: Response, signal: AbortSignal, onActivity = () => {}): AsyncGenerator<unknown> {
  if (!response.ok || !response.headers.get('content-type')?.includes('text/event-stream') || !response.body)
    throw new Error('실시간 조회를 사용할 수 없습니다.')
  const reader = response.body.getReader(), decoder = new TextDecoder()
  let buffer = ''
  try {
    for (;;) {
      signal.throwIfAborted()
      const {value, done} = await reader.read()
      if (done) return
      onActivity()
      buffer += decoder.decode(value, {stream: true})
      if (buffer.length > 2_000_000) throw new Error('실시간 응답 크기를 초과했습니다.')
      let match: RegExpExecArray | null
      while ((match = /\r?\n\r?\n/.exec(buffer))) {
        const frame = buffer.slice(0, match.index)
        buffer = buffer.slice(match.index + match[0].length)
        const lines = frame.split(/\r?\n/)
        if (!lines.includes('event:analysis') && !lines.includes('event: analysis')) continue
        const data = lines.filter(line => line.startsWith('data:')).map(line => line.slice(5).replace(/^ /, '')).join('\n')
        if (data) yield JSON.parse(data)
      }
    }
  } finally { await reader.cancel().catch(() => undefined); reader.releaseLock() }
}
