import {HeadlessBrowser} from '../headless-browser.mjs';

// Inspect the generated document, not a model's claim about its geometry.
// Returns diagnostics only; never edits the artifact or executes local commands.
export async function inspectSvgLayout(html,options={}) {
 const browser=new HeadlessBrowser();
 try {
  await browser.start();
  const frame=await browser.send('Page.getFrameTree',{},browser.session);
  await browser.send('Page.setDocumentContent',{frameId:frame.frameTree.frame.id,html},browser.session);
  const diagrams=await browser.evaluate(`(()=>{
   const result=[];
   for(const svg of document.querySelectorAll('svg')){
    const visible=e=>!e.closest('defs,marker,clipPath,mask')&&getComputedStyle(e).display!=='none';
    const point=(e,p)=>{const q=new DOMPoint(p.x,p.y).matrixTransform(e.getScreenCTM());return {x:q.x,y:q.y}};
    const box=e=>{const r=e.getBoundingClientRect();return {x:r.x,y:r.y,width:r.width,height:r.height}};
    const texts=[...svg.querySelectorAll('text')].filter(visible).map(e=>({text:e.textContent.trim(),box:box(e)}));
    const shapes=[...svg.querySelectorAll('rect,circle,ellipse,polygon,path')].filter(e=>visible(e)&&!e.hasAttribute('marker-end')&&typeof e.getTotalLength==='function'&&(e.tagName!=='path'||/[zZ]\\s*$/.test(e.getAttribute('d')||''))).map(e=>{
     const b=box(e),length=e.getTotalLength(),outline=[];
     for(let i=0;i<=160;i++)outline.push(point(e,e.getPointAtLength(length*i/160)));
     return {box:b,outline,label:'',shape:e.tagName};
    }).filter(n=>n.box.width>10&&n.box.height>10);
    for(const t of texts){const x=t.box.x+t.box.width/2,y=t.box.y+t.box.height/2;const n=shapes.filter(n=>x>=n.box.x&&x<=n.box.x+n.box.width&&y>=n.box.y&&y<=n.box.y+n.box.height).sort((a,b)=>a.box.width*a.box.height-b.box.width*b.box.height)[0];if(n)n.label+=(n.label?' ':'')+t.text;}
    const nodes=shapes.filter(n=>n.label);
    const edges=[...svg.querySelectorAll('path,line,polyline')].filter(e=>visible(e)&&getComputedStyle(e).markerEnd!=='none').map(e=>{
     const length=e.getTotalLength(),b=box(e),style=getComputedStyle(e);
     return {d:e.getAttribute('d')||e.outerHTML.slice(0,200),start:point(e,e.getPointAtLength(0)),end:point(e,e.getPointAtLength(length)),unwantedFill:e.tagName==='path'&&style.fill!=='none'&&style.fill!=='rgba(0, 0, 0, 0)'&&b.width>8&&b.height>8&&!/[zZ]\\s*$/.test(e.getAttribute('d')||'')};
    });result.push({nodes,edges});
   }return result;
  })()`);
  return diagnoseSvgLayout(diagrams,options);
 } finally {await browser.close();}
}

function distance(p,outline){
 let best=Infinity;
 for(let i=0;i<outline.length;i++){
  const a=outline[i],b=outline[i+1]||a,dx=b.x-a.x,dy=b.y-a.y,length=dx*dx+dy*dy;
  const t=length?Math.max(0,Math.min(1,((p.x-a.x)*dx+(p.y-a.y)*dy)/length)):0;
  best=Math.min(best,Math.hypot(p.x-a.x-t*dx,p.y-a.y-t*dy));
 }
 return best;
}
export function diagnoseSvgLayout(diagrams,{requireReadRetry=false}={}){
 const errors=[];let checkedEdges=0;
 for(const diagram of diagrams){
  const {edges}=diagram;
  const nodes=diagram.nodes.filter(n=>{
   if(!n.box)return true;
   const b=n.box,inside=diagram.nodes.filter(o=>o!==n&&o.box&&o.box.x>b.x&&o.box.y>b.y&&o.box.x+o.box.width<b.x+b.width&&o.box.y+o.box.height<b.y+b.height);
   const connected=edges.some(e=>distance(e.start,n.outline)<=10||distance(e.end,n.outline)<=10);
   return inside.length<2||connected;
  });
  if(!nodes.length||!edges.length)continue;
  const attach=p=>{const matches=nodes.map((n,i)=>({i,d:distance(p,n.outline)})).filter(x=>x.d<=10).sort((a,b)=>a.d-b.d);return matches[0]?.i;};
  const graph=new Map();
  for(const edge of edges){
   checkedEdges++;const from=attach(edge.start),to=attach(edge.end);
   if(edge.unwantedFill)errors.push('Connector '+JSON.stringify(edge.d)+' has a filled interior. Set fill="none" so the retry path does not become a solid polygon.');
   if(from===undefined)errors.push('Connector '+JSON.stringify(edge.d)+' starts away from every labelled node boundary. Connect its start to its actual source node.');
   if(to===undefined)errors.push('Connector '+JSON.stringify(edge.d)+' ends at ('+Math.round(edge.end.x)+','+Math.round(edge.end.y)+') away from every labelled node boundary. Extend it to its intended target node, not empty space.');
   if(from!==undefined&&to!==undefined){if(!graph.has(from))graph.set(from,[]);graph.get(from).push(to);}
  }
  const read=nodes.findIndex(n=>/원문|읽기|read/i.test(n.label));
  if(requireReadRetry&&read>=0){
   const searches=nodes.map((n,i)=>/검색|search/i.test(n.label)?i:-1).filter(i=>i>=0&&i!==read);
   if(searches.length){
    const seen=new Set([read]),todo=[read];
    while(todo.length){for(const n of graph.get(todo.shift())||[])if(!seen.has(n)&&!/답변|answer/i.test(nodes[n].label)){seen.add(n);todo.push(n);}}
    if(!searches.some(i=>seen.has(i)))errors.push('The requested read-failure retry has no directed route from '+JSON.stringify(nodes[read].label)+' back to a search node. A self-loop on reading is not re-search. Connect the failure branch to the search step, while preserving the successful answer path.');
   }
  }
  const decision=nodes.findIndex(n=>/성공\s*\?|success\s*\?|읽기.*성공|read.*success/i.test(n.label));
  if(read>=0&&decision>=0&&read!==decision){
   const seen=new Set([read]),todo=[read];while(todo.length){for(const n of graph.get(todo.shift())||[])if(!seen.has(n)){seen.add(n);todo.push(n);}}
   if(!seen.has(decision))errors.push('The source-read node '+JSON.stringify(nodes[read].label)+' has no directed route to decision '+JSON.stringify(nodes[decision].label)+'. Connect source reading to this decision before branching; do not bypass it with a direct answer arrow.');
  }
 }
 return {errors:[...new Set(errors)].slice(0,12),checkedEdges,coverage:checkedEdges?'svg-labelled-nodes-and-arrow-connectors':'unsupported-or-no-svg-edges'};
}
