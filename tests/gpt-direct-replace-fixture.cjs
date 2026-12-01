const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8');
const expected='line 1\nline 2';
function setup({draft='old draft from many turns ago',disabled=false,attachment=false,reject=false,replace=false,busy=false,buttons=1,origin=true}={}){
 let clicks=0,writes=0,selected=false,sent='';
 const el=(attrs={},extra={})=>({isConnected:true,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,...extra});
 let editor=el({}, {isContentEditable:true,innerText:draft,focus(){},childNodes:[]});
 let sends=Array.from({length:buttons},()=>el({'aria-label':'送信'},{disabled,click:()=>{clicks++;sent=editor.innerText;}}));
 const stop=el({'aria-label':'停止'});
 const scope=el({}, {querySelectorAll:s=>s==='button'?[...sends,...(busy?[stop]:[])]:s.startsWith('img,')?(attachment?[el()]:[]):[editor]});
 const document={querySelectorAll:()=>[scope],createRange:()=>({selectNodeContents:n=>{assert.equal(n,editor);selected=true;}}),execCommand:(op,_,value)=>{assert.equal(op,'insertText');assert.ok(selected);selected=false;writes++;if(reject)return false;editor.innerText=value.replace(/\n/g,'\n\n');if(replace){editor.isConnected=false;editor=el({}, {isContentEditable:true,innerText:draft,focus(){},childNodes:[]});}return true;}};
 const ctx=vm.createContext({location:{protocol:origin?'https:':'http:',port:'',hostname:'chatgpt.com'},document,getComputedStyle:()=>({visibility:'visible'}),window:{getSelection:()=>({removeAllRanges(){},addRange(){}})}});
 return {run:()=>vm.runInContext(code,ctx),clicks:()=>clicks,writes:()=>writes,sent:()=>sent,restore:()=>editor.innerText=draft,enable:()=>sends.forEach(s=>s.disabled=false)};
}
let x=setup();assert.equal(x.run().status,'sent_click');assert.equal(x.sent(),expected.replace(/\n/g,'\n\n'));assert.equal(x.clicks(),1);
x=setup({draft:''});assert.equal(x.run().status,'sent_click');
x=setup({disabled:true});assert.equal(x.run().status,'send_wait');assert.equal(x.clicks(),0);x.restore();x.enable();assert.equal(x.run().status,'sent_click');assert.equal(x.sent(),expected.replace(/\n/g,'\n\n'));assert.equal(x.clicks(),1);
for(const [options,status] of [[{attachment:true},'attachment_present'],[{reject:true},'input_failed'],[{replace:true},'send_wait'],[{busy:true},'generating'],[{buttons:2},'send_ambiguous'],[{origin:false},'origin']]){
 x=setup(options);assert.equal(x.run().status,status);assert.equal(x.clicks(),0);
}
console.log('PASS GPT replace any old draft, tolerate rendered newline changes, retry only known no-click, reject attachment and failed insertion');
