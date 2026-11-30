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
// The transfer acknowledgement is independent of preview rendering.
const z=fixture();assert.equal(z.run('init').status,'direct_ready');assert.equal(z.run('chunk').size,3);assert.equal(z.run('deliver').status,'direct_dispatched');assert.equal(z.dispatched,1);z.setBlocked(true);assert.equal(z.run('preview').imageState,'busy_or_alert');assert.equal(z.dispatched,1);assert.equal(z.run('clear').status,'cleared');
console.log('PASS direct file fixture',tab);
