// Synthetic local editor only: no service access.
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const dir=process.argv[2];
const scripts={};for(const k of ['write','clear','check','click'])scripts[k]=fs.readFileSync(dir+'/owned-'+k+'.js','utf8');
const expected='line 1\nline 2';
function setup(){
 let edits=0,clicks=0,attachment=false,events={};
 const el=(attrs={},extra={})=>({isConnected:true,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,...extra});
 let editor=el({}, {isContentEditable:true,innerText:'',childNodes:[],focus(){},addEventListener(n,fn){events[n]=fn;}});
 const send=el({'aria-label':'送信'},{click:()=>clicks++});
 const scope=el({}, {querySelectorAll:s=>s==='button'?[send]:s.startsWith('img,')?(attachment?[el()]:[]):[editor]});
 const document={querySelectorAll:()=>[scope],createRange:()=>({selectNodeContents(){},collapse(){}}),execCommand:(op,_,value)=>{if(op==='insertText')editor.innerText=value;else if(op==='delete'){editor.innerText='';edits++;}return true;}};
 const ctx=vm.createContext({location:{protocol:'https:',port:'',hostname:'chatgpt.com'},document,getComputedStyle:()=>({visibility:'visible'}),window:{getSelection:()=>({removeAllRanges(){},addRange(){}})}});
 return {run:k=>vm.runInContext(scripts[k],ctx).status,edit:()=>events.input(),replace:()=>{editor=el({}, {isContentEditable:true,innerText:expected,childNodes:[]});},attach:()=>{attachment=true;},type:t=>{editor.innerText=t;},value:()=>editor.innerText,edits:()=>edits,clicks:()=>clicks};
}
let x=setup();assert.equal(x.run('write'),'filled');assert.equal(x.run('check'),'draft_owned');assert.equal(x.run('clear'),'draft_cleared');assert.equal(x.value(),'');assert.equal(x.edits(),1);
x=setup();x.type(expected);assert.equal(x.run('clear'),'draft_unowned');assert.equal(x.value(),expected);assert.equal(x.edits(),0);
x=setup();x.run('write');x.edit();assert.equal(x.run('clear'),'draft_unowned');assert.equal(x.run('click'),'draft_changed');assert.equal(x.clicks(),0);
x=setup();x.run('write');x.replace();assert.equal(x.run('clear'),'draft_unowned');
x=setup();x.run('write');x.attach();assert.equal(x.run('clear'),'draft_unowned');assert.equal(x.run('click'),'draft_changed');assert.equal(x.clicks(),0);
x=setup();x.run('write');assert.equal(x.run('click'),'sent_click');assert.equal(x.clicks(),1);
console.log('PASS owned draft recovery, human edit protection, attachment and editor replacement');
