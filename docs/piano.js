'use strict';
(() => {
  const $ = id => document.getElementById(id);
  const status = message => { $('status').textContent = message; };
  const two = n => String(n).padStart(2,'0');
  const { names, notes } = window.FART_PIANO;
  const rate = 48000;
  const letterKeys = 'awsedftgyhujkolp;';
  const naturals = [0,2,4,5,7,9,11];
  const pitchNames = ['C','C♯','D','D♯','E','F','F♯','G','G♯','A','A♯','B'];
  const label = n => pitchNames[n%12] + (Math.floor(n/12)-2);
  const surfaces = [$('keys'),$('pads')];
  const switches = [], pads = [], waves = [], keyButtons = new Map(), pressed = new Map();
  const controls = [
    ['Tune', -24,24,0,' st'], ['Tone',0,100,90,'%'],
    ['Release',5,2000,85,' ms'],['Level',-48,6,-5,' dB']
  ];
  const settings = controls.map(c => c[3]);
  const portrait = matchMedia('(max-width:680px) and (orientation:portrait),(max-width:530px)');
  const short = matchMedia('(orientation:landscape) and (max-height:540px)');
  let preset=0, octave=0, padMode=false, audio, bus, buffers, pcm;
  let demo=null, take=null, replay=null, recording=null, busy=false;
  let sources=[], frameId=0, lastCursor=-2;
  const draw = document.querySelector('canvas').getContext('2d');
  const saturate = Float32Array.from({length:8193},(_,i) => Math.tanh((i/4096-1)*8));

  function parseBank(data) {
    const view=new DataView(data);
    let offset=0;
    const bank=names.map(() => {
      const n=view.getUint32(offset,true);
      offset+=4;
      if (n<1 || n>rate*10 || offset+n*2>data.byteLength) throw Error('Invalid sample bank');
      const samples=new Float32Array(n), shape=new Float32Array(196);
      for(let i=0;i<n;i++,offset+=2){
        const value=samples[i]=view.getInt16(offset,true)/32768;
        const bin=Math.floor(i*shape.length/n);
        shape[bin]=Math.max(shape[bin],Math.abs(value));
      }
      waves.push(shape);
      return samples;
    });
    if (offset!==data.byteLength) throw Error('Unexpected sample bank size');
    return bank;
  }

  function parameter(dest,value,time,smooth=true){
    if(smooth)dest.setTargetAtTime(value,time,.004);
    else dest.setValueAtTime(value,time);
  }
  function connect(ctx,cfg){
    const input=ctx.createBiquadFilter(), gain=ctx.createGain(), clip=ctx.createWaveShaper();
    input.type='lowpass';
    input.Q.value=-3;
    clip.curve=saturate;
    input.connect(gain).connect(clip).connect(ctx.destination);
    const apply=(i,value,t,smooth) => {
      if(i===1)parameter(input.frequency,Math.min(ctx.sampleRate*.48,280*75**(value/100)),t,smooth);
      if(i===3)parameter(gain.gain,10**(value/20)/8,t,smooth);
    };
    cfg.forEach((v,i)=>apply(i,v,ctx.currentTime,false));
    return {input,apply};
  }

  function unlock(){
    if(!pcm) return false;
    try {
      if(!audio || audio.state==='closed'){
        const Audio=window.AudioContext || window.webkitAudioContext;
        audio=new Audio({latencyHint:'interactive'});
        bus=connect(audio,settings);
        buffers=pcm.map(data=>{
          const b=audio.createBuffer(1,data.length,rate);
          b.getChannelData(0).set(data);
          return b;
        });
      }
      if(audio.state!=='running')audio.resume().catch(()=>status('Tap a key in Safari or Chrome to enable sound.'));
      return true;
    } catch { status('This browser could not start audio. Open in Safari or Chrome.'); return false; }
  }

  function voice(ctx,dest,p,n,velocity,start,tune){
    const player=ctx.createBufferSource(),volume=ctx.createGain();
    player.buffer=buffers[p];
    const speed=2**((n-60+tune)/12), level=(velocity/127)**1.25;
    player.playbackRate.value=speed;
    volume.gain.value=level;
    player.connect(volume).connect(dest.input);
    const length=buffers[p].duration/speed;
    player.start(start);
    return {player,volume,level,start,length,n,p,end:start+length,off:start+length};
  }
  function end(v,time,ms){
    if(!v || v.off<=time)return;
    v.off=time;
    v.end=Math.min(v.end,time+ms/1000);
    v.volume.gain.setValueAtTime(v.level,time);
    v.volume.gain.linearRampToValueAtTime(0,v.end);
    v.player.stop(v.end);
    if(v.event)Object.assign(v.event,{off:time-v.origin,release:ms});
  }
  function trigger(p,n,velocity){
    if(!unlock())return null;
    if(demo || replay)flush();
    const t=audio.currentTime;
    if(sources.length>=24) end(sources.shift(),t,4);
    const v=voice(audio,bus,p,n,velocity,t,settings[0]);
    if(recording){
      v.origin=recording.start;
      v.event={p,n,velocity,start:t-v.origin,tune:settings[0]};
      recording.hits.push(v.event);
    }
    sources.push(v);
    animate();
    return v;
  }

  function wave(cursor){
    if(lastCursor===cursor || !waves[preset])return;
    lastCursor=cursor;
    draw.clearRect(0,0,400,104);
    waves[preset].forEach((amp,i)=>{
      const h=Math.max(1,amp*50);
      draw.fillStyle=i*2+4<cursor?'#ffc162':'#80e0bb';
      draw.fillRect(i*2+4,52-h,1.65,2*h);
    });
    if(cursor>=0){draw.fillStyle='#fff4dc';draw.fillRect(cursor,0,3,104);}
  }
  function show(p){
    preset=p;
    $('num').textContent=two(p+1);
    $('sound').textContent=names[p];
    $('choices').value=String(p);
    switches.forEach((b,i)=>b.setAttribute('aria-pressed',String(p===i)));
    lastCursor=-2; wave(-1);
  }
  function choose(p){
    if(demo || replay)flush();
    show((p+12)%12);
  }
  function animate(){
    if(!frameId)frameId=requestAnimationFrame(frame);
  }
  function frame(){
    frameId=0;
    const t=audio?.currentTime||0;
    if(demo && t>=demo.start+20){ flush();return; }
    if(recording && t-recording.start>=60){ finishRecording();return; }
    sources=sources.filter(v=>v.end>t);
    const live=sources.filter(v=>v.start<=t);
    const latest=live.at(-1);
    if(demo && latest && preset!==latest.p)show(latest.p);
    const recent=live.reverse().find(v=>v.p===preset);
    wave(recent?Math.round(4+392*(t-recent.start)/recent.length):-1);
    for(const [n,b] of keyButtons)b.classList.toggle('on',live.some(v=>v.n===n&&v.off>t));
    pads.forEach((b,p)=>b.classList.toggle('on',live.some(v=>v.p===p&&v.off>t)));
    const playing=demo || replay || recording;
    const elapsed=playing?Math.max(0,t-playing.start):(take?.duration||0);
    $('clock').textContent=two(Math.floor(elapsed/60))+':'+two(Math.floor(elapsed%60));
    if(playing || sources.length)animate();
  }
  function buttons(){
    $('demo').disabled=!pcm || !!recording || busy;
    $('demo').textContent=demo?'■  Stop demo':'▶  Play demo';
    $('rec').disabled=!pcm || busy;
    $('rec').innerHTML=recording?'■ Stop':'<span>●</span> Rec';
    $('rec').setAttribute('aria-label',recording?'Stop recording':'Record a take');
    $('rec').classList.toggle('active',!!recording);
    $('play').textContent=replay?'Stop':'Play';
    $('play').classList.toggle('active',!!replay);
    $('save').disabled=$('play').disabled=!take || !!recording || busy;
    $('down').disabled=padMode||octave===-2;
    $('up').disabled=padMode||octave===2;
    animate();
  }
  function flush(){
    if(recording)finishRecording();
    pressed.clear();
    for(const v of sources){v.player.stop();v.volume.disconnect();}
    sources=[];
    if(demo){show(demo.original);demo=null;}
    if(replay){replay.player.stop();replay=null;}
    buttons();
  }
  $('flush').onclick=flush;
  $('demo').onclick=()=>{
    if(demo){flush();return;}
    if(!unlock())return;
    flush();
    demo={start:audio.currentTime+.025,original:preset};
    for(const [tick,bank,n,len,velocity] of notes){
      const start=demo.start+tick/1920;
      const v=voice(audio,bus,bank-1,n,velocity,start,settings[0]);
      end(v,start+len/1920,settings[2]);
      sources.push(v);
    }
    buttons();
  };
  $('rec').onclick=()=>{
    if(recording){finishRecording();return;}
    if(!unlock() || (take&&!confirm('Replace your last take? Save it first if you want to keep it.')))return;
    flush();status('');
    recording={start:audio.currentTime,cfg:settings.slice(),hits:[],changes:[]};
    buttons();
  };
  async function finishRecording(){
    const session=recording;
    recording=null;
    const duration=Math.min(60,Math.max(.01,audio.currentTime-session.start));
    flush();
    if(!session.hits.length){status('No notes recorded. Tap REC and play the keys.');return;}
    busy=true;buttons();status('Finishing your take…');
    try{
      const Offline=window.OfflineAudioContext || window.webkitOfflineAudioContext;
      const ctx=new Offline(1,Math.ceil(rate*duration),rate);
      const dest=connect(ctx,session.cfg);
      for(const change of session.changes) dest.apply(...change);
      for(const hit of session.hits){
        const v=voice(ctx,dest,hit.p,hit.n,hit.velocity,hit.start,hit.tune);
        if(hit.off!=null) end(v,hit.off,hit.release);
      }
      take=await ctx.startRendering();
      status('');
    }catch{status('Could not render that recording. Try a shorter take.');}
    finally{busy=false;buttons();}
  }
  $('play').onclick=()=>{
    if(replay){flush();return;}
    if(!unlock()||!take)return;
    flush();
    const player=audio.createBufferSource();
    player.buffer=take;
    player.connect(audio.destination);
    player.onended=()=>{if(replay?.player===player){replay=null;buttons();}};
    replay={start:audio.currentTime,player};player.start();buttons();
  };
  $('save').onclick=()=>{
    if(!take)return;
    const samples=take.getChannelData(0);
    const data=new DataView(new ArrayBuffer(44+samples.length*2));
    const ascii=(at,s)=>[...s].forEach((ch,i)=>data.setUint8(at+i,ch.charCodeAt(0)));
    const u32=(at,n)=>data.setUint32(at,n,true);
    const u16=(at,n)=>data.setUint16(at,n,true);
    ascii(0,'RIFF');u32(4,data.byteLength-8);ascii(8,'WAVEfmt ');u32(16,16);
    u16(20,1);u16(22,1);u32(24,rate);u32(28,rate*2);u16(32,2);u16(34,16);
    ascii(36,'data');u32(40,samples.length*2);
    samples.forEach((v,i)=>data.setInt16(44+2*i,Math.round(32767*Math.max(-1,Math.min(1,v))),true));
    const a=document.createElement('a');
    a.href=URL.createObjectURL(new Blob([data.buffer],{type:'audio/wav'}));
    a.download='Fart Piano.wav';document.body.append(a);a.click();a.remove();
    setTimeout(()=>URL.revokeObjectURL(a.href),30000);
  };

  function button(parent,txt,desc){
    const b=document.createElement('button');
    b.textContent=txt;b.title=desc;b.setAttribute('aria-label',desc);
    $(parent).append(b);
    return b;
  }
  names.forEach((name,p)=>{
    $('choices').add(new Option(two(p+1)+'   '+name,String(p)));
    const b=button('presets',two(p+1),name);
    b.onclick=()=>choose(p);
    switches.push(b);
    const pad=button('pads',name,name);
    pad.dataset.pad=p;pads.push(pad);
  });
  $('prev').onclick=()=>choose(preset-1);
  $('next').onclick=()=>choose(preset+1);
  $('choices').onchange=e=>choose(Number(e.target.value));

  controls.forEach(([name,low,high,initial,unit],i)=>{
    const el=document.createElement('div');
    el.className='knob';el.tabIndex=0;el.setAttribute('role','slider');
    el.setAttribute('aria-label',name);
    el.setAttribute('aria-valuemin',low);el.setAttribute('aria-valuemax',high);
    el.innerHTML='<i><u></u></i><b></b>';
    const title=el.querySelector('b');
    const normalized=()=>((settings[i]-low)/(high-low))**(i===2?.285:1);
    let resetTimer, gesture, tapped=0;
    function change(value,feedback=true){
      settings[i]=Math.max(low,Math.min(high,Math.round(value)));
      if(bus)bus.apply(i,settings[i],audio.currentTime);
      if(recording && (i===1||i===3))recording.changes.push([i,settings[i],audio.currentTime-recording.start]);
      const display=settings[i]+unit;
      el.setAttribute('aria-valuenow',settings[i]);el.setAttribute('aria-valuetext',display);
      el.style.setProperty('--angle',(normalized()*300-150)+'deg');
      el.title=name+' · '+display;
      clearTimeout(resetTimer);
      title.textContent=feedback?display:name.toUpperCase();
      if(feedback)resetTimer=setTimeout(()=>title.textContent=name.toUpperCase(),900);
    }
    change(initial,false);
    el.onpointerdown=e=>{
      if(gesture || e.button!==0)return;
      e.preventDefault(); el.setPointerCapture(e.pointerId);
      if(e.timeStamp-tapped<340 && tapped>0)change(initial);
      tapped=e.timeStamp;
      gesture={id:e.pointerId,y:e.clientY,start:normalized()};
    };
    el.onpointermove=e=>{
      if(gesture?.id!==e.pointerId)return;
      if(Math.abs(gesture.y-e.clientY)>4)tapped=0;
      const n=Math.min(1,Math.max(0,gesture.start+(gesture.y-e.clientY)/(e.shiftKey?680:145)));
      change(low+(high-low)*n**(i===2?1/.285:1));
    };
    el.onlostpointercapture=()=>gesture=null;
    el.onkeydown=e=>{
      const delta=i===2?10:1;
      const values={ArrowUp:settings[i]+delta,ArrowRight:settings[i]+delta,
        ArrowDown:settings[i]-delta,ArrowLeft:settings[i]-delta,Home:low,End:high,Enter:initial};
      if(Object.hasOwn(values,e.key)){e.preventDefault();change(values[e.key]);}
    };
    $('dials').append(el);
  });

  let first=48,whiteCount=22;
  function buildKeys(){
    for(const id of pressed.keys())release(id);
    keyButtons.clear();$('keys').replaceChildren();
    first=(portrait.matches?60:48)+12*octave;
    whiteCount=portrait.matches?10:short.matches?17:22;
    const add=(n,kind,position)=>{
      const txt=matchMedia('(pointer:coarse)').matches ? '' : letterKeys[n-60-octave*12]?.toUpperCase()||'';
      const b=button('keys',txt || (n%12===0?label(n):''),label(n));
      b.className=kind;b.dataset.note=n;
      if(kind==='black'){b.style.left=position*100/whiteCount+'%';b.style.width=60/whiteCount+'%';}
      keyButtons.set(n,b);
    };
    for(let j=0;j<whiteCount;j++){
      const n=first+Math.floor(j/7)*12+naturals[j%7];
      add(n,'white',j);
      if(j+1<whiteCount && j%7!==2 && j%7!==6)add(n+1,'black',j+1);
    }
    buttons();
  }
  function moveOctave(delta){octave=Math.min(2,Math.max(-2,octave+delta));buildKeys();}
  $('up').onclick=()=>moveOctave(1);
  $('down').onclick=()=>moveOctave(-1);
  $('mode').onclick=()=>{
    for(const id of pressed.keys())release(id);
    padMode=!padMode;
    $('keys').hidden=padMode;$('pads').hidden=!padMode;
    $('mode').textContent=padMode?'Keys':'Pads';
    $('mode').setAttribute('aria-label',padMode?'Switch to keys':'Switch to pads');
    buttons();
  };
  function release(id){
    const old=pressed.get(id);
    if(old?.v && old.pad==null)end(old.v,audio.currentTime,settings[2]);
    pressed.delete(id);
  }
  function press(id,b,velocity){
    if(pressed.get(id)?.button===b)return;
    release(id);
    if(!b || !pcm)return;
    const pad=b.dataset.pad;
    if(pad!=null)choose(+pad);
    const v=trigger(preset,pad!=null?60:+b.dataset.note,velocity);
    pressed.set(id,{button:b,v,pad});
  }
  for(const surface of surfaces){
    const track=e=>{
      const hit=document.elementFromPoint(e.clientX,e.clientY)?.closest('button');
      const target=surface.contains(hit)?hit:null;
      const r=target?.getBoundingClientRect();
      const velocity=r?Math.round(95+32*(e.clientY-r.top)/r.height):110;
      press(e.pointerId,target,velocity);
    };
    surface.onpointerdown=e=>{
      if(e.button!==0)return;
      e.preventDefault();surface.setPointerCapture(e.pointerId);track(e);
    };
    surface.onpointermove=e=>{if(surface.hasPointerCapture(e.pointerId))track(e);};
    surface.onlostpointercapture=surface.onpointerup=surface.onpointercancel=e=>release(e.pointerId);
    surface.onclick=e=>{
      if(e.detail===0 && e.target.matches('button')){
        press('virtual',e.target,116);setTimeout(()=>release('virtual'),300);
      }
    };
  }
  window.addEventListener('keydown',e=>{
    if(e.altKey||e.ctrlKey||e.metaKey||e.repeat||$('guide').closest('dialog').open||e.target.tagName==='SELECT')return;
    const key=e.key.toLowerCase();
    if(key==='escape'){flush();return;}
    if(!padMode && (key==='z'||key==='x')){moveOctave(key==='z'?-1:1);return;}
    const index=letterKeys.indexOf(key);
    if(index>=0)press(e.code,padMode?pads[index]:keyButtons.get(60+octave*12+index),112);
  });
  window.addEventListener('keyup',e=>release(e.code));
  window.addEventListener('blur',()=>{for(const id of pressed.keys())release(id);});
  document.addEventListener('visibilitychange',()=>{if(document.hidden)flush();});
  $('help').onclick=()=>document.querySelector('dialog').showModal();
  portrait.addEventListener('change',buildKeys);
  short.addEventListener('change',buildKeys);
  buildKeys();
  show(0);
  // Derive links from the deployed project URL. No hard-coded personal GitHub account.
  const repo=location.pathname.split('/').filter(Boolean)[0];
  const account=location.hostname.match(/^([a-z0-9-]+)\.github\.io$/i);
  if(account && repo && /^[a-z0-9_.-]+$/i.test(repo)){
    const home='https://github.com/'+account[1]+'/'+repo;
    for(const id of ['android','windows']){
      const link=$(id);
      link.href=home+'/releases/latest/download/'+link.getAttribute('href').slice(2);
    }
    $('source').href=home;
  }else if(location.protocol!=='file:'){
    document.querySelector('.downloads').hidden=true;
  }
  async function load(){
    if(window.EMBEDDED_BANK){
      const hex=window.EMBEDDED_BANK;
      const bytes=new Uint8Array(hex.length/2);
      for(let i=0;i<bytes.length;i++)bytes[i]=parseInt(hex.slice(2*i,2*i+2),16);
      return bytes.buffer;
    }
    const response=await fetch('./bank.bin');
    if(!response.ok)throw Error('Sample bank unavailable');
    return response.arrayBuffer();
  }
  load().then(data=>{
    pcm=parseBank(data);status('');show(0);buttons();
    // Register after the bank arrives so a first visit can reuse the network cache.
    if(location.protocol!=='file:' && 'serviceWorker' in navigator){
      navigator.serviceWorker.register('./service-worker.js').catch(()=>{});
    }
  }).catch(()=>status('Sounds could not load. Check your connection and reload.'));
})();
