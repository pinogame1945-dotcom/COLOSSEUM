const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8'),tab=Number(process.argv[3]),mode=process.argv[4];
function el(text='',attrs={},map={}){return {innerText:text,isConnected:true,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,querySelectorAll:s=>map[s]||[],querySelector:s=>(map[s]||[])[0]||null,closest:()=>null};}
function run(existing,ambiguous=false,ready=true,home=false,hidden=false,route=null,failed=false){
 const editor=el(),scope=el();scope.querySelectorAll=s=>s==='button'?[]:s==='[data-composer-trailing-controls]'?[el()]:[editor];let doc;
 if(home)editor.closest=s=>s==='form'?scope:null;
 if(tab===0){
  const user=el('hello Copy',{}, {'.whitespace-pre-wrap':ambiguous?[el('hello'),el('other')]:[el('hello')]});
  const turn=el('',{'data-turn-key':'new-turn'},{'[data-search-result-target]':[user]});if(hidden)turn.getClientRects=()=>[];
  doc=el('',{}, {'[data-thread-scroll-footer]':home?[]:[scope],'[data-virtualized-turn]':existing?[turn]:[],'[data-virtualized-turn],[data-response-body],[data-message-author-role]':existing?[turn]:[]});
 }else{
  const bubble=el('hello Copy',{}, {'p.whitespace-pre-wrap':ambiguous?[el('hello'),el('other')]:[el('hello')]});
  const user=el('',{'data-message-role':'user','data-message-id':'new-user'},{'.bg-chat-user-bubble':[bubble],'span.text-text-destructive':failed?[el('配信が確認されていません')]:[]});
  const log=el('',{}, {'[data-message-item][data-message-role]':existing?[user]:[]});
  doc=el('',{}, {'[data-hatch-composer-root]':[scope],'[role="log"]':[log],'[data-message-item],[data-hatch-assistant-message-body]':existing?[user]:[]});
 }
 if(home){const original=doc.querySelectorAll;doc.querySelectorAll=s=>s.includes('[data-composer-markdown]')?[editor]:original(s);}
 doc.readyState=ready?'complete':'loading';
 return vm.runInNewContext(code,{location:{protocol:'https:',port:'',hostname:tab===0?'chatgpt.com':'muse.ai',pathname:route||(tab===0?'/':'/thread/new')},document:doc,getComputedStyle:()=>({visibility:'visible',flexDirection:'column'})});
}
if(mode==='posted'){assert.equal(run(false).status,'empty');assert.equal(run(true).status,'posted');assert.equal(run(true).user,'hello');assert.equal(run(true).marker,tab===0?'new-turn':'new-user');assert.equal(run(true,true).status,'unknown');if(tab===1){const failed=run(true,false,true,false,false,null,true);assert.equal(failed.status,'delivery_unconfirmed');assert.equal(failed.marker,'new-user');}}
else if(mode==='restore'){assert.equal(run(false).status,'turn_missing');assert.equal(run(true).status,'restored');assert.equal(run(true).lastRole,'user');assert.equal(run(true,false,false).status,'document_loading');}else{assert.equal(run(false).status,'blank');assert.equal(run(true).status,'not_blank');assert.equal(run(false,false,false).status,'not_ready');assert.equal(run(false,false,false).reason,'document_loading');assert.equal(run(true).reason,'existing_messages');if(tab===0){assert.equal(run(false,false,true,true).status,'blank');assert.equal(run(false,false,true,true).source,'home_composer');assert.notEqual(run(true,false,true,true).status,'blank');assert.equal(run(true,false,true,true,true).status,'blank');assert.equal(run(false,false,true,true,false,'/c/old').status,'not_ready');}}
if(mode==='blank'&&tab===1)assert.equal(run(false,false,true,false,false,'/').reason,'not_new_route');
console.log('PASS',mode,tab);
