const fs=require('fs'),vm=require('vm'),assert=require('assert');
const [write,ready,click,foreign]=process.argv.slice(2).map(x=>fs.readFileSync(x,'utf8'));
function harness({existing=false,delay=false}={}){
 let card=existing?el():null,clicks=0,writes=0;
 function el(){return {isConnected:true,disabled:false,readOnly:false,innerText:'',textContent:'',childNodes:[],getAttribute:()=>null,hasAttribute:()=>false,getClientRects:()=>[{}],querySelectorAll:()=>[],closest:()=>null,contains:()=>false,focus:()=>{}};}
 const button=el();button.click=()=>{clicks++;};
 const scope=el(),editor=el();editor.closest=()=>scope;
 scope.querySelectorAll=s=>s==='[data-testid="file-thumbnail"]'?(card?[card]:[]):s==='button[data-testid="chat-input-send"]'?[button]:[];
 const doc=el();doc.querySelectorAll=s=>s==='[data-testid="chat-input"][contenteditable="true"]'?[editor]:[];
 doc.createRange=()=>({selectNodeContents(){},collapse(){}});
 doc.execCommand=(cmd,unused,body)=>{writes++;assert.equal(cmd,'insertText');assert.equal(body,'line 1\nline 2');if(!delay)card=el();return true;};
 const ctx=vm.createContext({location:{protocol:'https:',hostname:'claude.ai',port:'',pathname:'/chat/12345678-1234-1234-1234-123456789abc',search:'',hash:''},document:doc,getComputedStyle:()=>({visibility:'visible',flexDirection:'column'}),window:{getSelection:()=>({removeAllRanges(){},addRange(){}})}});
 return {run:s=>vm.runInContext(s,ctx),add:()=>{card=el();},remove:()=>{card=null;},clicks:()=>clicks,writes:()=>writes};
}
let h=harness();assert.equal(h.run(write).status,'filled');assert.equal(h.run(ready).match,'owned_paste_card');assert.equal(h.run(write).status,'filled');assert.equal(h.writes(),1);assert.equal(h.run(foreign).status,'draft_changed');assert.equal(h.run(click).status,'sent_click');assert.equal(h.run(click).status,'draft_changed');assert.equal(h.clicks(),1);
h=harness({existing:true});assert.equal(h.run(write).reason,'unowned_attachment');assert.equal(h.run(ready).status,'draft_changed');assert.equal(h.writes(),0);assert.equal(h.clicks(),0);
h=harness({delay:true});assert.equal(h.run(write).status,'verify_pending');assert.equal(h.run(ready).status,'send_wait');h.add();assert.equal(h.run(ready).match,'owned_paste_card');h.add();assert.equal(h.run(click).status,'draft_changed');assert.equal(h.clicks(),0);
h=harness();h.run(write);h.remove();assert.equal(h.run(ready).status,'draft_changed');
console.log('PASS Claude paste card ownership, conversion, no duplicate, foreign and replaced card');
