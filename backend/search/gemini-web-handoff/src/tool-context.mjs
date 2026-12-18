// Reconcile the known Codex planning section with the actual request schema.
// Never rewrite user/tool content or unrelated system sections.
export function reconcileToolContext(body) {
  const names = (body.tools || []).map(t => t.function?.name).filter(Boolean);
  if (names.some(n => n === 'update_plan' || n.endsWith('_update_plan'))) return body;
  let changed = false;
  const rewrite = text => text.replace(/^## Planning\r?\n[\s\S]*?(?=^## |$(?![\s\S]))/gm, section => {
    if (!section.includes('You have access to an `update_plan` tool')) return section;
    changed = true;
    return '## Planning\n\nFor multi-step work, maintain a concise plan and communicate relevant progress. The update_plan tool is not available in this session; do not call it. Use only tools declared in the current request.\n\n';
  });
  const messages = body.messages.map(m => {
    if (!['system', 'developer'].includes(m.role)) return m;
    if (typeof m.content === 'string') return {...m, content: rewrite(m.content)};
    if (!Array.isArray(m.content)) return m;
    return {...m, content: m.content.map(p => typeof p.text === 'string' ? {...p, text: rewrite(p.text)} : p)};
  });
  return changed ? {...body, messages} : body;
}
