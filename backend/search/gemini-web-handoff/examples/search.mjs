import {randomBytes} from 'node:crypto';
import {createWebService,WEB_INSTRUCTIONS} from '../src/web-tools.mjs';
import {compactWebOutput} from '../src/web-output.mjs';
// Public query only. Explicit manual execution makes real public web requests.
// No API key is required for this text-only example; vision is not enabled.
const query=process.argv.slice(2).join(' ');
if(!query)throw Error('Usage: node examples/search.mjs PUBLIC_QUERY');
const expires=Date.now()+60000;
const service=await createWebService({apiKey:'HEADLESS_ONLY_NO_API_KEY',token:randomBytes(32).toString('hex'),
  budget:{remainingMs:()=>Math.max(0,expires-Date.now()),reserve:()=>false},
  prefetch:true,searchMode:'headless'});
try {console.log(JSON.stringify(compactWebOutput(await service.run('web_search',{query})),null,2));}
finally {await service.close();}
// Host must add WEB_INSTRUCTIONS and wire evidence/progress guards separately.
