// Fetch source text alongside search results without another model round trip.
// Search snippets never count as page evidence. Read errors remain explicit.
export async function searchAndRead({query,preferredDomains=[],search,read,onEvent=()=>{}}){
 const start=Date.now();const result=await search();
 const tokens=(query.toLowerCase().match(/[a-z][a-z0-9.-]{2,}/g)||[]).map(t=>t.replace(/[.-]/g,''));
 const domains=preferredDomains.map(x=>x.toLowerCase().replace(/^www\./,''));
 const score=url=>{try{const h=new URL(url).hostname.toLowerCase().replace(/^www\./,'');return domains.some(d=>h===d||h.endsWith('.'+d))?100:tokens.some(t=>h.split('.').slice(0,-1).includes(t))?10:0;}catch{return -1;}};
 const latest=/latest|newest|current|최신/i.test(query)||(/\bLTS\b/i.test(query)&&!/[0-9]/.test(query));
 const overview=url=>{try{return /^\/(?:(?:downloads?|releases?)\/?)?$/.test(new URL(url).pathname)?1:0;}catch{return 0;}};
 const sourceCandidates=[...(result.sources||[])];
 // A requested primary domain is a known public navigation target even when
 // search returns only third-party summaries. Read its landing page directly.
 const landingDomains=domains.length?domains:[...new Set(sourceCandidates.filter(s=>score(s.url)===10).map(s=>new URL(s.url).hostname.replace(/^www\./,'')))];
 for(const domain of landingDomains)if(/^[a-z0-9.-]+\.[a-z]{2,}$/.test(domain)&&!sourceCandidates.some(s=>score(s.url)>=0&&new URL(s.url).hostname.replace(/^www\./,'')===domain&&(!latest||overview(s.url))))sourceCandidates.unshift({url:'https://'+domain+'/',title:domain});
 const preferred=sourceCandidates.filter(s=>score(s.url)===100);
 const chosen=[...new Map((preferred.length?preferred:sourceCandidates).filter(s=>score(s.url)>=0).map(s=>[s.url,s])).values()].sort((a,b)=>score(b.url)-score(a.url)||(latest?overview(b.url)-overview(a.url):0)).slice(0,2);
 const pages=await Promise.all(chosen.map(async s=>{
  try{const p=await read(s.url);onEvent({kind:'web_page_prefetched',url:p.url,characters:p.text.length});return {...p,text:p.text.slice(0,7000),truncated:p.truncated||p.text.length>7000};}
  catch(e){return {url:s.url,error:e.message};}
 }));
 // Follow an actual release link for an explicitly labeled current version;
 // never manufacture a version/date or URL from a guessed naming convention.
 if(latest){
  for(const page of [...pages]){
   const version=page.text?.match(/\bv?(\d+\.\d+\.\d+)\s+Latest\s+(?:LTS|Stable|Release)\b/i)?.[1];
   if(!version)continue;
   const link=page.links?.find(l=>{try{return new URL(l.url).hostname===new URL(page.url).hostname&&l.url.includes(version)&&/release|blog/i.test(l.url)&&!pages.some(p=>p.url===l.url);}catch{return false;}});
   if(link){try{const p=await read(link.url);pages.push({...p,text:p.text.slice(0,10000)});onEvent({kind:'web_release_followed',url:p.url,version});}catch(e){pages.push({url:link.url,error:e.message});}break;}
  }
 }
 onEvent({kind:'web_search_read_complete',elapsed_ms:Date.now()-start,pages_read:pages.filter(p=>!p.error).length});
 return {...result,sources:(result.sources||[]).slice(0,6),pages,evidence_note:'Only successful pages[].text contains retrieved source text. Search snippets are unverified summaries. A version mentioned on a page is not necessarily current: respect superseded notices and compare the overview. Verify each date for the exact version and distinguish timezones. For official-source requests, confirm dates on official pages, not third-party summaries. Read additional sources if these do not answer the question.'};
}
