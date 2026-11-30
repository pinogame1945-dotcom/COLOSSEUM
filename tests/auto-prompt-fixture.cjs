// Synthetic DOM only; no service connection.
const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8'),tab=Number(process.argv[3]);
function el(text='',attrs={},map={}){
 return {innerText:text,isConnected:true,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,querySelectorAll:s=>map[s]||[],querySelector:s=>(map[s]||[])[0]||null,closest:()=>null};
}
function run(ambiguous=false,restricted=false,withComposer=false){
 const editor=el(),scope=el('',{}, {'button':[]});
 scope.querySelectorAll=s=>s==='button'?[]:[editor];
 let doc;
 if(tab===0){
  const marker=el('',{'data-chatgpt-selection-message-id':'answer-2'});
  const content=el('answer',{}, {'[data-chatgpt-selection-message-id]':[marker]});
  const user=el('hello\nCopy Edit',{}, {'.whitespace-pre-wrap':ambiguous?[el('hello'),el('other')]:[el('hello')]});
  const state=el('',{'data-talvt-turn-state':'complete'});
  const turn=el('',{}, {'[data-response-body]':[content],'[data-talvt-turn-state]':[state],'[data-search-result-target]':[user]});
  doc=el('',{}, {'[data-thread-scroll-footer]':restricted&&!withComposer?[]:[scope],'[data-virtualized-turn]':[turn]});
  if(restricted)doc.body=el('一時的な制限により、このチャットを読み込めません。 しばらくしてからもう一度試してください。');
 }else{
  const bubble=el('hello Copy',{}, {'p.whitespace-pre-wrap':ambiguous?[el('hello'),el('other')]:[el('hello')]});
  const user=el('hello Copy Edit',{'data-message-role':'user','data-message-id':'user-2'},{'.bg-chat-user-bubble':[bubble]});
  const extra=el('',{'data-message-role':'assistant'});
  const reply=el('',{'data-message-role':'assistant','data-message-id':'answer-2'},{'[data-hatch-assistant-message-body]':[el('answer')]});
  const log=el('',{}, {'[data-message-item][data-message-role]':[user,extra,reply]});
  doc=el('',{}, {'[data-hatch-composer-root]':[scope],'[role="log"]':[log]});
 }
 return vm.runInNewContext(code,{location:{protocol:'https:',port:'',hostname:tab===0?'chatgpt.com':'muse.ai'},document:doc,window:{getSelection:()=>''},getComputedStyle:()=>({visibility:'visible',flexDirection:'column'})});
}
const result=run();
assert.equal(result.status,'ok');assert.equal(result.text,'answer');assert.equal(result.user,'hello');
assert.equal(result.userSource,tab===0?'gpt_text':'muse_paragraph');
if(tab===1)assert.equal(result.userId,'user-2');
assert.equal(run(true).user,'');
if(tab===0){assert.equal(run(false,true).status,'service_restricted');assert.equal(run(false,true,true).status,'ok');}
console.log('PASS auto prompt fixture',tab);
