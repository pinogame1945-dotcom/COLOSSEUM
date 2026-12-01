const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8');
function el(text='',attrs={},map={},shown=true){
 return {innerText:text,textContent:text,isConnected:true,getClientRects:()=>shown?[{}]:[],getAttribute:k=>attrs[k]??null,querySelectorAll:s=>map[s]||[],querySelector:s=>(map[s]||[])[0]||null,closest:()=>null};
}
function run(mode){
 const editor=el(),stop=el('',{'aria-label':'Stop'});
 const scope=el('',{},{'button':mode==='stop'?[stop]:[],'textarea,[role="textbox"][contenteditable="true"]':[editor]});
 const bubble=el('',{}, {'p.whitespace-pre-wrap':[el('prompt')]});
 const user=el('',{'data-message-role':'user','data-message-id':'post-2'},{'.bg-chat-user-bubble':[bubble]});
 const old=el('',{'data-message-role':'assistant','data-message-id':'old'},{'[data-hatch-assistant-message-body]':[el('old')]});
 const body=el('answer',{}, {},mode!=='hidden-body');
 const flag=el('',{'data-hatch-markdown-streaming':'true'});
 const reply=el('',{'data-message-role':'assistant','data-message-id':'answer-2','data-message-turn-id':'turn-2',...(mode==='busy'?{'aria-busy':'true'}:{})},{
  '[data-hatch-assistant-message-body]':[body],
  '[data-hatch-markdown-streaming="true"],[aria-busy="true"]':mode==='streaming'?[flag]:[],
  '[data-hatch-markdown-streaming="true"]':mode==='streaming'?[flag]:[]
 },mode!=='hidden-row');
 const rows=[old,user,...(mode==='missing'?[]:[reply])];
 const log=el('',{}, {'[data-message-item][data-message-role]':rows});
 const doc=el('',{}, {'[data-hatch-composer-root]':[scope],'[role="log"]':[log]});
 doc.visibilityState='hidden';doc.readyState='complete';doc.hasFocus=()=>false;
 return vm.runInNewContext(code,{location:{protocol:'https:',port:'',hostname:'muse.ai'},document:doc,window:{getSelection:()=>''},getComputedStyle:()=>({visibility:'visible',flexDirection:'column'})});
}
const ok=run('ok');
assert.equal(ok.status,'ok');assert.equal(ok.text,'answer');assert.equal(ok.museDiag.raw.chars,6);assert.equal(ok.museDiag.visible.chars,6);
assert.equal(ok.museDiag.raw.userId,'post-2');assert.equal(ok.museDiag.raw.answerId,'muse-turn:turn-2');
assert.equal(ok.museDiag.visibility,'hidden');
for(const mode of ['busy','streaming','stop']){
 const r=run(mode);assert.equal(r.status,'generating');assert.equal(r.text,undefined);assert.equal(r.museDiag.raw.chars,6);
 if(mode==='stop')assert.equal(r.museDiag.composerBusy,true);
 else assert.equal(r.museDiag.visible.blocked,true);
}
const hidden=run('hidden-row');assert.equal(hidden.status,'no_reply');assert.equal(hidden.museDiag.raw.turns,3);assert.equal(hidden.museDiag.visible.turns,2);assert.equal(hidden.museDiag.raw.chars,6);assert.equal(hidden.museDiag.visible.chars,0);
const hiddenBody=run('hidden-body');assert.equal(hiddenBody.status,'response_missing');assert.equal(hiddenBody.museDiag.raw.chars,6);assert.equal(hiddenBody.museDiag.visible.chars,0);
const missing=run('missing');assert.equal(missing.status,'no_reply');assert.equal(missing.museDiag.raw.lastRole,'user');assert.equal(missing.museDiag.raw.chars,0);assert.equal(missing.museDiag.raw.answerId,'');
console.log('PASS Muse background probe');
