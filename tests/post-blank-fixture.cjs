const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8'),tab=Number(process.argv[3]),mode=process.argv[4];
function el(text='',attrs={},map={}){return {innerText:text,isConnected:true,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,querySelectorAll:s=>map[s]||[],querySelector:s=>(map[s]||[])[0]||null,closest:()=>null};}
function run(existing,ambiguous=false,ready=true,home=false){
 const editor=el(),scope=el();scope.querySelectorAll=s=>s==='button'?[]:s==='[data-composer-trailing-controls]'?[el()]:[editor];let doc;
 if(home)editor.closest=s=>s==='form'?scope:null;
 if(tab===0){
  const user=el('hello Copy',{}, {'.whitespace-pre-wrap':ambiguous?[el('hello'),el('other')]:[el('hello')]});
  const turn=el('',{'data-turn-key':'new-turn'},{'[data-search-result-target]':[user]});
  doc=el('',{}, {'[data-thread-scroll-footer]':home?[]:[scope],'[data-virtualized-turn]':existing?[turn]:[],'[data-virtualized-turn],[data-response-body],[data-message-author-role]':existing?[turn]:[]});
 }else{
  const bubble=el('hello Copy',{}, {'p.whitespace-pre-wrap':ambiguous?[el('hello'),el('other')]:[el('hello')]});
  const user=el('',{'data-message-role':'user','data-message-id':'new-user'},{'.bg-chat-user-bubble':[bubble]});
  const log=el('',{}, {'[data-message-item][data-message-role]':existing?[user]:[]});
  doc=el('',{}, {'[data-hatch-composer-root]':[scope],'[role="log"]':[log],'[data-message-item],[data-hatch-assistant-message-body]':existing?[user]:[]});
 }
 if(home){const original=doc.querySelectorAll;doc.querySelectorAll=s=>s.includes('[data-composer-markdown]')?[editor]:original(s);}
 doc.readyState=ready?'complete':'loading';
 return vm.runInNewContext(code,{location:{protocol:'https:',port:'',hostname:tab===0?'chatgpt.com':'muse.ai',pathname:'/'},document:doc,getComputedStyle:()=>({visibility:'visible',flexDirection:'column'})});
}
if(mode==='posted'){assert.equal(run(false).status,'empty');assert.equal(run(true).status,'posted');assert.equal(run(true).user,'hello');assert.equal(run(true).marker,tab===0?'new-turn':'new-user');assert.equal(run(true,true).status,'unknown');}
else{assert.equal(run(false).status,'blank');assert.equal(run(true).status,'not_blank');assert.equal(run(false,false,false).status,'not_ready');assert.equal(run(false,false,false).reason,'document_loading');assert.equal(run(true).reason,'existing_messages');if(tab===0){assert.equal(run(false,false,true,true).status,'blank');assert.equal(run(false,false,true,true).source,'home_composer');assert.notEqual(run(true,false,true,true).status,'blank');}}
console.log('PASS',mode,tab);
