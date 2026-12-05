import assert from 'node:assert/strict'
const { chromium } = await import(process.env.SCROLLFACT_PLAYWRIGHT_MODULE || 'playwright')
const browser = await chromium.launch({ headless: true, executablePath: process.env.SCROLLFACT_BROWSER_PATH })
try {
 const page = await browser.newPage({viewport:{width:440,height:900}})
 page.on('pageerror',e=>console.error(e.message))
 await page.addInitScript(()=>{window.chrome={runtime:{id:'qa',sendMessage:async()=>({tabId:1}),onMessage:{addListener:()=>{},removeListener:()=>{}}},tabs:{sendMessage:async()=>({ok:true})}}})
 const profile={id:'qa',hasKey:true,provider:'gemini',model:'gemini-test',follow:true,mode:'reader'}
 let limits={model:'gemini-test',rpm:4,tpm:180000,userConfigured:false}, saves=0
 await page.route('**/v1/reader/profile',r=>r.fulfill({json:profile}))
 await page.route('**/v1/reader/gemini-limits',r=>{
  if(r.request().method()==='POST') {const v=r.request().postDataJSON(); assert.equal(v.profileId,'qa'); assert.equal(v.model,'gemini-test'); limits={...limits,rpm:v.rpm,tpm:v.tpm,userConfigured:true};saves++}
  return r.fulfill({json:limits})
 })
 await page.goto((process.env.SCROLLFACT_PREVIEW_URL || 'http://127.0.0.1:5173') + '/reader.html')
 await page.getByRole('button',{name:'설정',exact:true}).click()
 await page.getByRole('button',{name:/Gemini 호출 한도/}).click()
 await page.locator('#gemini-rpm').fill('0')
 await page.getByRole('button',{name:'확인한 한도 적용'}).click()
 await page.getByText('RPM·TPM에 양의 정수 한도를 입력해 주세요.').waitFor()
 assert.equal(saves,0)
 await page.locator('#gemini-rpm').fill('20')
 await page.locator('#gemini-tpm').fill('1000000')
 await page.getByRole('button',{name:'확인한 한도 적용'}).click()
 await page.getByText(/저장했어요. 재시작 없이/).waitFor()
 assert.equal(saves,1)
 await page.getByRole('button',{name:'설정으로 돌아가기'}).click()
 await page.getByRole('button',{name:/Gemini 호출 한도/}).click()
 assert.equal(await page.locator('#gemini-rpm').inputValue(),'20')
 assert.equal(await page.locator('#gemini-tpm').inputValue(),'1000000')
 if(process.env.SCROLLFACT_SCREENSHOT) await page.screenshot({path:process.env.SCROLLFACT_SCREENSHOT})
 console.log('Gemini limits UI: validation, save and reload passed (mock API; no production quota mutation)')
} finally {await browser.close()}
