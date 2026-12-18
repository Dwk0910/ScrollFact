import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
import {stripTypeScriptTypes} from 'node:module'
const code=stripTypeScriptTypes(readFileSync(new URL('../src/shared/preparedArticle.ts',import.meta.url),'utf8'))
const {articleServer,PREPARED_SERVER}=await import(`data:text/javascript;base64,${Buffer.from(code).toString('base64')}`)
test('only the requested article uses prepared responses, ignoring navigation query/hash',()=>{
 for(const suffix of ['', '?ntype=RANKING', '#comments'])assert.equal(articleServer('https://live.test','https://n.news.naver.com/article/056/0012310537'+suffix),PREPARED_SERVER)
})
test('other articles, lookalike hosts, credentials, invalid URLs retain the real server',()=>{
 for(const url of ['https://n.news.naver.com/article/056/0012310538','https://n.news.naver.com/article/056/0012310537/more','https://n.news.naver.com.evil.test/article/056/0012310537','https://user@n.news.naver.com/article/056/0012310537','http://n.news.naver.com/article/056/0012310537','invalid',''])assert.equal(articleServer('https://live.test',url),'https://live.test')
})
