const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const dir=process.argv[2],scripts={};for(const k of ['body','snapshot','clear','planned'])scripts[k]=fs.readFileSync(dir+'/gpt-recover-'+k+'.js','utf8');
const expected='line 1\nline 2';
function setup(value){
 let cleared=0,events={},attachment=false;
 const el=(attrs={},extra={})=>({isConnected:true,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,...extra});
 let editor=el({}, {isContentEditable:true,innerText:value,childNodes:[],focus(){},addEventListener(n,fn){events[n]=fn;}});
 const scope=el({}, {querySelectorAll:s=>s==='button'?[]:s.startsWith('img,')?(attachment?[el()]:[]):[editor]});
 const document={querySelectorAll:()=>[scope],createRange:()=>({selectNodeContents(){}}),execCommand:op=>{assert.equal(op,'delete');editor.innerText='';cleared++;return true;}};
 const ctx=vm.createContext({location:{protocol:'https:',port:'',hostname:'chatgpt.com'},document,getComputedStyle:()=>({visibility:'visible'}),window:{getSelection:()=>({removeAllRanges(){},addRange(){}})}});
 return {run:k=>vm.runInContext(scripts[k],ctx),edit:()=>events.input(),attach:()=>attachment=true,restore:()=>editor.innerText=value,cleared:()=>cleared};
}
let h=setup(expected);assert.equal(h.run('body').status,'draft_owned');assert.equal(h.run('body').bodyMatch,true);
h=setup(expected);assert.equal(h.run('planned').status,'draft_unowned');
h=setup('layout changed');assert.equal(h.run('snapshot').status,'draft_owned');assert.equal(h.run('snapshot').bodyMatch,false);assert.equal(h.run('clear').status,'draft_clear_requested');assert.equal(h.run('snapshot').status,'draft_empty');h.restore();assert.equal(h.run('snapshot').status,'draft_owned');
h=setup('layout changed');h.run('snapshot');h.run('clear');h.restore();h.edit();assert.equal(h.run('clear').status,'draft_unowned');assert.equal(h.cleared(),1);
h=setup('different');assert.equal(h.run('clear').status,'draft_unowned');assert.equal(h.cleared(),0);
h=setup(expected);h.run('body');h.edit();assert.equal(h.run('clear').status,'draft_unowned');assert.equal(h.cleared(),0);
h=setup(expected);h.attach();assert.equal(h.run('clear').status,'draft_unowned');assert.equal(h.cleared(),0);
console.log('PASS GPT durable draft recovery, observed-only clearing, restoration and manual draft protection');
