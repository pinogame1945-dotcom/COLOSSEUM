const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict'),path=require('node:path');
const dir=process.argv[2],tab=Number(process.argv[3]);
const url=tab===0?'https://chatgpt.com/c/test':'https://muse.ai/thread/test';
function element(attrs={},extra={}){return {isConnected:true,disabled:false,readOnly:false,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,closest:()=>null,...extra};}
function fixture(){
 let dispatched=0,preview=false,blocked=false;
 const editor=element({},tab===0?{isContentEditable:true,innerText:''}:{isContentEditable:false,value:''});
 const form={contains:e=>e===editor};
 const input=element({}, {multiple:true,accept:'',files:[],closest:()=>tab===0?form:null,dispatchEvent:e=>{assert.equal(e.type,'change');dispatched++;preview=true;}});
 const fileLabel=element({title:'test-report-2026.pdf'},{childElementCount:0,textContent:'test-report-2026.pdf'});
 const scope=element({}, {querySelectorAll:s=>s==='img'||s==='button'||s.includes('progress')?[]:s.includes('[title]')?(preview?[fileLabel]:[]):[editor]});
 const document={querySelectorAll:s=>s==='input[type=file]'?[input]:s.includes('progress')?(blocked?[element({'aria-busy':'true'})]:[]):[scope]};
 class File {constructor(parts,name,opts){this.bytes=Buffer.concat(parts.map(p=>Buffer.from(p)));this.size=this.bytes.length;this.name=name;this.type=opts.type;}}
 class DataTransfer {constructor(){this.files=[];this.items={add:f=>this.files.push(f)};}}
 const ctx=vm.createContext({window:{},document,location:{href:url,protocol:'https:',port:'',hostname:tab===0?'chatgpt.com':'muse.ai'},getComputedStyle:()=>({visibility:'visible'}),File,DataTransfer,Event:class{constructor(type){this.type=type;}},atob:s=>Buffer.from(s,'base64').toString('binary')});
 const run=op=>vm.runInContext(fs.readFileSync(path.join(dir,'direct-'+op+'.js'),'utf8'),ctx);
 return {run,input,ctx,setBlocked:v=>{blocked=v;},get dispatched(){return dispatched;}};
}
const x=fixture();assert.equal(x.run('init').status,'direct_ready');assert.equal(x.run('chunk').size,3);assert.equal(x.run('deliver').status,'direct_dispatched');assert.equal(x.dispatched,1);assert.deepEqual([...x.input.files[0].bytes],[1,2,3]);assert.equal(x.input.files[0].name,'test-report-2026.pdf');const ready=x.run('preview');assert.equal(ready.imageState,'preview_ready');assert.equal(ready.filenameMatched,true);assert.equal(ready.pageBlocked,0);x.setBlocked(true);const blocked=x.run('preview');assert.equal(blocked.imageState,'busy_or_alert');assert.equal(blocked.filenameMatched,true);assert.equal(blocked.pageBlocked,1);x.setBlocked(false);assert.equal(x.run('deliver').status,'attachment_not_empty');assert.equal(x.dispatched,1);assert.equal(x.run('clear').status,'cleared');
const y=fixture();assert.equal(y.run('init').status,'direct_ready');assert.equal(y.run('deliver').status,'size_mismatch');assert.equal(y.dispatched,0);y.ctx.location.href=url+'/changed';assert.equal(y.run('chunk').status,'thread_changed');
// Synthetic thumbnail card with explicit truncation; no provider DOM claimed.
function cardFixture({label='test-report-2…',remove=true,unlabelled=false,outside=false,busy=false,editorName=false,split=false}={}){
 const rect=(left,top,width,height)=>({left,top,width,height,right:left+width,bottom:top+height});
 const thumb=element({src:'data:image/png;base64,AA'},{complete:true,naturalWidth:122,getBoundingClientRect:()=>rect(10,10,122,90)});
 const nameNode=element({}, {textContent:label,innerText:label,childElementCount:split?2:0,getBoundingClientRect:()=>rect(10,100,122,25),closest:()=>editorName?{}:null});
 const close=element(unlabelled?{}:{'aria-label':'Remove file'},{getBoundingClientRect:()=>rect(120,0,24,24)});
 const card=element({}, {contains:e=>e===thumb&&!outside,querySelectorAll:s=>s==='button,[role=button]'&&remove?[close]:[],querySelector:()=>null,getBoundingClientRect:()=>rect(10,0,145,125)});
 nameNode.parentElement=card;
 const editor=element({},tab===0?{isContentEditable:true,innerText:''}:{isContentEditable:false,value:''});
 const scope=element({}, {querySelectorAll:s=>s==='img'?[thumb]:s==='button'?[]:s.includes('progress')?[]:s.includes('[title]')?[nameNode]:[editor]});
 card.parentElement=scope;
 const document={querySelectorAll:s=>s.includes('progress')?(busy?[element({'aria-busy':'true'})]:[]):[scope]};
 return vm.runInNewContext(fs.readFileSync(path.join(dir,'direct-preview.js'),'utf8'),{document,window:{},location:{href:url,protocol:'https:',port:'',hostname:tab===0?'chatgpt.com':'muse.ai'},getComputedStyle:()=>({visibility:'visible'})});
}
assert.equal(cardFixture().fileMatch,'truncated_card');
assert.equal(cardFixture({unlabelled:true}).imageState,'preview_ready');
assert.equal(cardFixture({label:'test-report-2026.pdf',split:true}).fileMatch,'exact');
for(const options of [{remove:false},{outside:true},{label:'other-report-2…'},{label:'test…'},{label:'test-report-2'},{editorName:true}])assert.equal(cardFixture(options).imageState,'ambiguous');
assert.equal(cardFixture({busy:true}).imageState,'busy_or_alert');
console.log('PASS direct file fixture',tab);
