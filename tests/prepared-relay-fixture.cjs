// Offline synthetic DOM tests: no service network or login.
const vm=require('node:vm');
const fs=require('node:fs');
const assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8');
const tab=Number(process.argv[3]);
const click=process.argv[4]==='true';
const body='line 1\nline 2';
function run({draft=body,blocks=null,buttons=1,disabled=false,busy=false,scopes=1,editors=1,origin=true}={}){
 let clicks=0;
 function element(attrs={},extra={}){
  return {isConnected:true,disabled:false,readOnly:false,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,...extra};
 }
 const editor=element({},tab===0?{isContentEditable:true,innerText:draft,childNodes:blocks||[]}:{isContentEditable:false,value:draft});
 const sends=Array.from({length:buttons},()=>element({'aria-label':'送信'},{disabled,click:()=>clicks++}));
 const stop=element({'aria-label':'停止'});
 const scope=element({}, {querySelectorAll:s=>s==='button'?[...sends,...(busy?[stop]:[])]:Array.from({length:editors},()=>editor)});
 const document={querySelectorAll:()=>Array.from({length:scopes},()=>scope)};
 const result=vm.runInNewContext(code,{location:{protocol:origin?'https:':'http:',port:'',hostname:tab===0?'chatgpt.com':'muse.ai'},document,getComputedStyle:()=>({visibility:'visible'})});
 return {status:result.status,clicks};
}
assert.deepEqual(run(),{status:click?'sent_click':'send_ready',clicks:click?1:0});
assert.deepEqual(run({buttons:0}),{status:'send_wait',clicks:0});
assert.deepEqual(run({disabled:true}),{status:'send_wait',clicks:0});
assert.deepEqual(run({buttons:2}),{status:'send_ambiguous',clicks:0});
assert.deepEqual(run({draft:'changed'}),{status:'draft_changed',clicks:0});
assert.deepEqual(run({busy:true}),{status:'generating',clicks:0});
assert.deepEqual(run({scopes:2}),{status:'composer_missing',clicks:0});
assert.deepEqual(run({editors:2}),{status:'composer_ambiguous',clicks:0});
assert.deepEqual(run({origin:false}),{status:'origin',clicks:0});
if(tab===0){
 const p=text=>({nodeType:1,tagName:'P',childNodes:[{nodeType:3,nodeValue:text}]});
 const empty={nodeType:1,tagName:'P',hasAttribute:k=>k==='data-empty-paragraph',childNodes:[{nodeType:1,tagName:'BR'}]};
 const wrapper={nodeType:1,tagName:'DIV',childNodes:[p('line 1'),p('line 2')]};
 assert.deepEqual(run({draft:'line 1\n\nline 2',blocks:[wrapper]}),{status:click?'sent_click':'send_ready',clicks:click?1:0});
 assert.deepEqual(run({draft:'line 1\n\nline 2',blocks:[p('line 1'),empty,p('line 2')]}),{status:'draft_changed',clicks:0});
 assert.deepEqual(run({draft:'line 1\n\nline 2',blocks:[p('line 1'),p('line 2')]}),{status:click?'sent_click':'send_ready',clicks:click?1:0});
 assert.deepEqual(run({draft:'line 1\n\nline 3',blocks:[p('line 1'),p('line 3')]}),{status:'draft_changed',clicks:0});
 assert.deepEqual(run({draft:'line 1\n\nline 2',blocks:[p('line 1'),p(''),p('line 2')]}),{status:'draft_changed',clicks:0});
}
console.log('PASS offline prepared draft tests',tab,click);
