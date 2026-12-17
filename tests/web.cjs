const {chromium}=require('playwright');
const http=require('node:http'), path=require('node:path'), fs=require('node:fs'), assert=require('node:assert/strict');
const root=path.resolve("docs");
const types={'.html':'text/html','.js':'text/javascript','.css':'text/css','.webp':'image/webp','.png':'image/png','.webmanifest':'application/manifest+json'};
const prefix='/FartPiano/';
const releaseURL='https://github.com/SLAGPILE/FartPiano/releases';
const creatorURL='https://x.com/SLAGPILE';
async function checkReleaseLink(page){
  const plate=page.locator('#piano .plate-brand');
  assert(await plate.isVisible());
  assert.equal(await plate.textContent(),'PORCELAIN AUDIO');
  assert(await plate.evaluate(el=>el.scrollWidth<=el.clientWidth+1 &&
    el.getBoundingClientRect().bottom<=document.querySelector('.lcd').getBoundingClientRect().top));
  const credit=page.locator('footer').getByRole('link',{name:/Made by SLAGPILE on X/});
  assert(await credit.isVisible());
  assert.equal((await credit.textContent()).trim(),'Made by SLAGPILE');
  assert.equal(await credit.getAttribute('href'),creatorURL);
  assert.equal(await credit.getAttribute('target'),'_blank');
  assert.equal(await credit.getAttribute('rel'),'noopener noreferrer');
  assert(!(await page.locator('header').textContent()).includes('SLAGPILE'));
  assert(await credit.evaluate(el=>el.getBoundingClientRect().top>=document.querySelector('#piano').getBoundingClientRect().bottom));
  const link=page.getByRole('link',{name:/Get VST or Android app version/});
  assert(await link.isVisible());
  assert.equal(await link.getAttribute('href'),releaseURL);
  assert.equal(await link.getAttribute('target'),'_blank');
  assert((await link.getAttribute('rel')).includes('noopener'));
  assert(await link.evaluate(el=>el.getBoundingClientRect().right<=innerWidth));
  const assets={android:'FartPiano.apk',windows:'FartPiano-Windows-VST3.zip',source:'FartPiano-source.zip'};
  for(const [id,filename] of Object.entries(assets)){
    const download=page.locator('dialog #'+id);
    assert.equal(await download.getAttribute('href'),releaseURL+'/latest/download/'+filename);
    assert.equal(await download.getAttribute('rel'),'noopener noreferrer');
    assert.equal(await download.getAttribute('target'),'_blank');
  }
}
async function checkAudioSession(browser,url){
  for(const mode of ['supported','read-only','missing']){
    const page=await browser.newPage({viewport:{width:390,height:844},hasTouch:true,isMobile:true});
    try{
      await page.addInitScript(mode=>{
        window.audioEvents=[];
        const session={
          set type(value){
            audioEvents.push(value);
            if(mode==='read-only')throw new TypeError('Read-only session');
          }
        };
        Object.defineProperty(navigator,'audioSession',{value:mode==='missing'?undefined:session});
        window.AudioContext=class extends AudioContext {
          constructor(options){
            super(options);
            audioEvents.push('context');
            window.testContext=this;
          }
        };
      },mode);
      await page.goto(url);
      await page.locator('#demo:enabled').waitFor();
      assert.deepEqual(await page.evaluate(()=>window.audioEvents),[]);
      await page.locator('#keys .white').first().tap();
      await page.waitForFunction(()=>window.testContext?.currentTime>0,{},{timeout:4000});
      await page.locator('#demo').tap();
      assert.deepEqual(await page.evaluate(()=>window.audioEvents),
        mode==='missing'?['context']:['playback','context']);
      assert.equal(await page.locator('#status').innerText(),'');
      assert.match(await page.locator('#demo').innerText(),/Stop demo/);
    }finally{await page.close();}
  }
  console.log('First tap requests playback before audio starts. Read-only and absent APIs work.');
}
const requests=[];
const server=http.createServer((req,res)=>{
  const key=req.url.split('?')[0].slice(prefix.length)||'index.html';
  const f=path.join(root,key);
  if(!req.url.startsWith(prefix)||!/^[-\w.]+$/.test(key)||!fs.existsSync(f)||!fs.statSync(f).isFile()){res.writeHead(404).end();return}
  requests.push([key,fs.statSync(f).size]);
  res.writeHead(200,{'Content-Type':types[path.extname(f)]||'application/octet-stream','Cache-Control':'public, max-age=600'});
  fs.createReadStream(f).pipe(res)
});
(async()=>{
  await new Promise(r=>server.listen(0,'127.0.0.1',r));
  const url='http://127.0.0.1:'+server.address().port+prefix;
  let browser;
  try{
    browser=await chromium.launch({executablePath:process.env.CHROME_EXE,headless:true,args:['--disable-background-networking','--no-first-run','--mute-audio']});
    const errs=[];
    const open=async(width,height,file=false)=>{
      const page=await browser.newPage({viewport:{width,height},hasTouch:width<1000,isMobile:width<1000});
      page.setDefaultTimeout(10000);
      page.on('pageerror',e=>errs.push(e.message));
      page.on('console',m=>{if(m.type()==='error')errs.push(m.text())});
      await page.goto(file?require("node:url").pathToFileURL(path.resolve('build/FartPiano.html')).href:url);
      await page.locator('#demo:enabled').waitFor();
      await checkReleaseLink(page);
      return page;
    };
    const shot=async(page,file)=>{
      await page.screenshot({path:'build/web-'+file+'.png',fullPage:true});
      assert(await page.evaluate(()=>document.body.scrollWidth<=innerWidth));
      console.log(file,await page.evaluate(()=>[innerWidth,innerHeight,document.body.scrollWidth,document.body.scrollHeight, document.querySelector('#keys').children.length]));
    };
    const p=await open(1366,830);
    await p.waitForFunction(()=>!!navigator.serviceWorker.controller);
    console.log('bytes',requests.reduce((v,r)=>v+r[1],0),requests.map(r=>r[0]));
    await shot(p,'desktop');
    for (const [w,h,name] of [[390,844,'phone'],[844,390,'side'],[360,690,'small'],[768,1024,'tablet']]){
      const q=await open(w,h);
      await q.locator('#demo').tap();
      await q.waitForTimeout(120);
      await shot(q,name);
      await q.close();
    }
    const local=await open(1280,800,true);
    await shot(local,'download');
    for (const [selector,target] of [['#releases',releaseURL],['footer .maker',creatorURL]]) {
      await local.context().route(target,route=>route.fulfill({contentType:'text/html',body:'Link test'}));
      const popup=local.context().waitForEvent('page',{timeout:4000});
      await local.locator(selector).click();
      const externalPage=await popup;
      await externalPage.waitForURL(target,{timeout:4000});
      assert.equal(await externalPage.evaluate(()=>window.opener),null);
      await externalPage.close();
    }
    await local.locator('#help').click();
    for(const id of ['android','windows','source'])assert(await local.locator('#'+id).isVisible());
    await local.keyboard.press('Escape');
    await tests(p,local,open,shot);
    await checkAudioSession(browser,url);
    const deployed=await browser.newPage({serviceWorkers:'block'});
    await deployed.route('**/*',route=>{
      const url=new URL(route.request().url());
      const file=url.pathname.slice(prefix.length)||'index.html';
      if(!/^[a-z0-9.-]+$/i.test(file)||!url.pathname.startsWith(prefix))return route.abort();
      return route.fulfill({path:path.join(root,file),contentType:types[path.extname(file)]||'application/octet-stream'});
    });
    await deployed.goto('https://slagpile.github.io/FartPiano/');
    await deployed.locator('#demo:enabled').waitFor();
    await checkReleaseLink(deployed);
    await shot(deployed,'pages');
    assert.deepEqual(errs,[]);
  }finally{await browser?.close();server.close()}
})().catch(e=>{console.error(e);process.exitCode=1});
async function tests(p,local,open,shot){
 const shown=async(page,s)=>assert.equal(await page.locator('#sound').innerText(),s);
 await p.locator('#next').click();
 await shown(p,'Brass Blast');
 await p.locator('#prev').click();
 await p.locator('#choices').selectOption('8');
 await shown(p,'Butt Kick');
 for(let n=0;n<12;n++){
   await p.locator('#presets button').nth(n).click();
   assert.equal(await p.locator('#num').innerText(),String(n+1).padStart(2,'0'));
 }
 await p.locator('#presets button').first().click();
 await p.locator('#rec').click();
 for (const k of ['a','d','g'])await p.keyboard.down(k);
 await p.waitForTimeout(130);
 assert.equal(await p.locator('#keys .on').count(),3);
 await shot(p,'chord');
 for (const k of ['a','d','g'])await p.keyboard.up(k);
 const dial=p.locator('.knob').nth(0);
 await dial.focus();await p.keyboard.press('ArrowUp');
 assert.equal(await dial.getAttribute('aria-valuenow'),'1');
 await p.keyboard.press('Enter');
 assert.equal(await dial.getAttribute('aria-valuenow'),'0');
 await p.locator('#mode').click();
 await p.locator('#pads button').nth(9).click();
 await shown(p,'Snare Spray');
 await p.waitForTimeout(180);
 await p.locator('#rec').click();
 await p.locator('#save:enabled').waitFor();
 await p.locator('#play').click();
 await p.waitForTimeout(80);
 assert.equal(await p.locator('#play').textContent(),'Stop');
 await p.locator('#flush').click();
 const download=p.waitForEvent('download');
 await p.locator('#save').click();
 await (await download).saveAs('build/web-take.wav');
 const wave=fs.readFileSync('build/web-take.wav');
 assert.equal(wave.toString('ascii',0,4),'RIFF');
 assert.equal(wave.readUInt32LE(24),48000);
 assert.equal(wave.length,wave.readUInt32LE(40)+44);
 assert(wave.length>15000 && wave.subarray(44).some(b=>b!==0));
 await p.locator('#help').click();assert(await p.locator('dialog').isVisible());await p.keyboard.press('Escape');
 await p.context().setOffline(true);
 await p.reload();
 await p.locator('#demo:enabled').waitFor();
 const iconSizes=await p.evaluate(async()=>{
    const manifest=await (await fetch('./app.webmanifest')).json();
    const urls=[...manifest.icons.map(i=>i.src),document.querySelector('link[rel=icon]').href,
                document.querySelector('link[rel=apple-touch-icon]').href];
    return Promise.all(urls.map(async url=>{
      const icon=new Image();
      icon.src=url;
      await icon.decode();
      return [icon.naturalWidth,icon.naturalHeight];
    }));
 });
 assert.deepEqual(iconSizes,[[192,192],[512,512],[512,512],[48,48],[192,192]]);
 await p.locator('#demo').click();
 await p.waitForTimeout(2350);
 await shown(p,'Tiny Toot');
 await p.locator('#flush').click();
 await shown(p,'Grand Fart');
 await p.context().setOffline(false);
 console.log('12 presets, chord, dial, pads, record, replay, save, offline reload + demo passed');
 const m=await open(390,844);
 const c=await m.context().newCDPSession(m);
 const coords=await m.locator('#keys .white').evaluateAll(keys=>[0,2,4].map((n,i)=>{
   const b=keys[n].getBoundingClientRect();return {x:b.x+b.width/2,y:b.bottom-20,id:i+1};
 }));
 await c.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:coords});
 await m.waitForTimeout(100);
 assert.equal(await m.locator('#keys .on').count(),3);
 await c.send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});
 await m.waitForTimeout(130);
 assert.equal(await m.locator('#keys .on').count(),0);
 await m.locator('#mode').tap();
 await m.locator('#pads button').nth(2).tap();
 await shown(m,'Tiny Toot');
 await shot(m,'touch');
 await local.locator('#demo').click();
 await local.waitForTimeout(145);
 assert.equal(await local.locator('#keys .on').count(),1);
 await local.locator('#flush').click();
 console.log('Mobile simultaneous touches, pads and local standalone player passed');
}
