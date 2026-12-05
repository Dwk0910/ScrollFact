// Three lines of type fold onto a shared baseline, join, then unfold.
// Each pose gives time followed by three sets of centre x/y and width/height.
const poses=[
  [0,   18,13,18,3.2,   20,20,22,3.2,   15,27,12,3.2],
  [.08, 16,13,14,3.4,   20,20,22,3.2,   18,27,18,3.2],
  [.17, 11,16,5.8,5.8,  22,20,15,3.6,   23,27,15,3.2],
  [.26, 11,20,5.6,5.6,  20,18,6,6,      29,24,5.6,5.6],
  [.34, 11,20,5.6,5.6,  20,20,5.6,5.6,  29,20,5.6,5.6],
  [.42, 13,20,9,4.6,    20,20,10,4.6,   27,20,9,4.6],
  [.50, 12,20,10,4,     20,20,12,4,     28,20,10,4],
  [.57, 13,20,10,4,     20,20,12,4,     27,20,10,4],
  [.65, 11,18,6,5.6,    20,20,6,5.6,    29,20,5.6,5.6],
  [.74, 15,13,12,3.4,   20,20,7,4.8,    28,24,6,5],
  [.84, 20,13,22,3.2,   17,20,16,3.2,   21,27,10,3.4],
  [.94, 19,13,20,3.2,   20,20,22,3.2,   15,27,12,3.2],
  [1,   18,13,18,3.2,   20,20,22,3.2,   15,27,12,3.2],
]
export const motionMs=2160

function geometry(t:number,dot:number){
  const i=Math.max(0,poses.findIndex(row=>row[0]>=t)-1)
  const b=poses[i],c=poses[i+1]
  const a=poses[i-1]??[poses.at(-2)![0]-1,...poses.at(-2)!.slice(1)]
  const d=poses[i+2]??[1+poses[1][0],...poses[1].slice(1)]
  const dt=c[0]-b[0],u=(t-b[0])/dt
  const [x,y,w,h]=[1,2,3,4].map(offset=>{
    const k=4*dot+offset
    const start=(c[k]-a[k])*dt/(c[0]-a[0]),end=(d[k]-b[k])*dt/(d[0]-b[0])
    return b[k]+u*(start+u*(3*(c[k]-b[k])-2*start-end+u*(2*(b[k]-c[k])+start+end)))
  })
  return {x:x-w/2,y:y-h/2,width:w,height:h,rx:Math.min(w,h)/2,ry:Math.min(w,h)/2}
}

// The standalone preview and the widget use identical geometry. CSS owns
// playback so there is no timer or animation loop when the guard is idle.
export function motionSvg(frame?:number){
  const dots=[0,1,2]
  const css=frame===undefined?dots.map(i=>{
    const keys=Array.from({length:49},(_,n)=>{
      const props=Object.entries(geometry(n/48,i)).map(([k,v])=>k+':'+v.toFixed(2)+'px').join(';')
      return (100*n/48).toFixed(3)+'%{'+props+'}'
    }).join('')
    return '@keyframes rgFlow'+i+'{'+keys+'}.rgDrop'+i+'{animation:rgFlow'+i+' '+motionMs+'ms linear infinite}'
  }).join(''):''
  const shapes=dots.map(i=>{
    const attrs=Object.entries(geometry(frame??0,i)).map(([k,v])=>k+'="'+v.toFixed(3)+'"').join(' ')
    return '<rect class="rgDrop'+i+'" '+attrs+'/>'
  }).join('')
  return `<svg xmlns="http://www.w3.org/2000/svg" class="flow" width="40" height="40" viewBox="0 0 40 40" aria-hidden="true">
    <style>${css}@media(prefers-reduced-motion:reduce){.flow rect{animation:none!important}}</style>
    <defs>
      <linearGradient id="rgInk" x1=".15" y1=".25" x2=".85" y2=".75">
        <stop stop-color="#0589ff"/><stop offset=".43" stop-color="#1958ff"/><stop offset="1" stop-color="#6326df"/>
      </linearGradient>
      <filter id="rgJoin" x="0" y="0" width="40" height="40" filterUnits="userSpaceOnUse" color-interpolation-filters="sRGB">
        <feGaussianBlur stdDeviation=".72"/>
        <feColorMatrix values="0 0 0 0 1  0 0 0 0 1  0 0 0 0 1  0 0 0 16 -7.5"/>
      </filter>
      <mask id="rgShape" maskUnits="userSpaceOnUse" x="0" y="0" width="40" height="40">
        <g fill="white" filter="url(#rgJoin)">${shapes}</g>
      </mask>
    </defs>
    <rect width="40" height="40" fill="url(#rgInk)" mask="url(#rgShape)"/>
  </svg>`
}

export function guardMark(logo:string){
  return `<span class="crop"><img alt="" src="${logo}"></span>${motionSvg()}<svg class="tick" viewBox="0 0 40 40" aria-hidden="true"><path pathLength="1" d="M11 20.4 17.5 27 29 13.5"/></svg>`
}
