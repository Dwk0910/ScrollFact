import { nodeSelector, type CollectedComment } from './comments'
/** Keep the element tree stable so server-generated nth-of-type paths still match. */
export function serializeUpload(document: Document, comments?:CollectedComment[], remember?:(selector:string,comment:CollectedComment)=>void): string {
  const clone = document.documentElement.cloneNode(true) as HTMLElement
  const images = document.querySelectorAll('img')
  clone.querySelectorAll('img').forEach((image, index) => {
    const original = images[index]
    const url = original?.currentSrc || original?.dataset.src || original?.src
    if (url && /^https?:\/\//i.test(url)) image.setAttribute('data-scrollfact-image-src', url)
    const rect = original?.getBoundingClientRect()
    // Tiny rendered icons and tracking pixels are not article illustrations.
    if (rect && rect.width > 0 && rect.height > 0 && rect.width <= 48 && rect.height <= 48)
      image.setAttribute('data-scrollfact-image-decorative', 'true')
  })
  clone.querySelectorAll('#scrollfact-root, [data-scrollfact-root]').forEach(node => node.remove())
  clone.classList.remove('scrollfact-open')
  clone.style.removeProperty('--scrollfact-offset')
  clone.querySelectorAll('.scrollfact-active').forEach(node => node.classList.remove('scrollfact-active'))
  for (const element of clone.querySelectorAll('*')) {
    for (const attribute of [...element.attributes]) {
      if (/^on/i.test(attribute.name) || ['value', 'checked', 'selected', 'nonce'].includes(attribute.name))
        element.removeAttribute(attribute.name)
    }
  }
  for (const element of clone.querySelectorAll('script, style, noscript, textarea, select, [contenteditable]:not([contenteditable="false"]), [hidden], [aria-hidden="true"]')) {
    const walker = document.createTreeWalker(element, NodeFilter.SHOW_TEXT)
    while (walker.nextNode()) walker.currentNode.textContent = ''
  }
  if(comments?.length){
    // Replace the preview comments in the snapshot, never the visible article.
    clone.querySelectorAll('[data-comment-body],.comment-body,.comment-content,.u_cbox_contents,[itemtype$="/Comment"] [itemprop=text]').forEach(e=>{e.textContent=''})
    const collection=document.createElement('sf-comments');collection.className='comments'
    clone.querySelector('body')!.append(collection)
    const nodes=new Map<string,{root:HTMLElement;body:HTMLElement;comment:CollectedComment}>()
    for(const comment of comments){
      const root=document.createElement('div');root.className='comment'
      const body=document.createElement('p');body.setAttribute('data-comment-body','');body.textContent=comment.text
      root.append(body);nodes.set(comment.selector,{root,body,comment})
    }
    for(const {root,comment} of nodes.values()){
      const parent=comment.parentSelector?nodes.get(comment.parentSelector):undefined
      const seen=new Set([comment.selector]);let ancestor=parent,cycle=false
      while(ancestor){
        if(seen.has(ancestor.comment.selector)){cycle=true;break}
        seen.add(ancestor.comment.selector)
        ancestor=ancestor.comment.parentSelector?nodes.get(ancestor.comment.parentSelector):undefined
      }
      // Preserve nesting for the existing server CommentParentContext extractor.
      ;(parent&&!cycle&&parent.comment.url===comment.url?parent.root:collection).append(root)
    }
    // Compute paths after all siblings exist, matching the server's selector rules.
    for(const {body,comment} of nodes.values())remember?.(nodeSelector(body),comment)
  }
  // XML keeps script-inserted block children inside p intact on the server.
  return `<!--scrollfact-dom-v1-->${new XMLSerializer().serializeToString(clone)}`
}
