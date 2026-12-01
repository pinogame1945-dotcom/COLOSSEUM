// Synthetic DOM only; no service connection.
const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8'),tab=Number(process.argv[3]);
function el(text='',attrs={},map={}){
 return {innerText:text,isConnected:true,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,querySelectorAll:s=>map[s]||[],querySelector:s=>(map[s]||[])[0]||null,closest:()=>null};
}
function run(ambiguous=false,restricted=false,withComposer=false,mode='plain'){
 const editor=el(),scope=el('',{}, {'button':[]});
 scope.querySelectorAll=s=>s==='button'?(tab===0&&mode==='busy'?[el('',{'data-testid':'stop-button'})]:[]):[editor];
 let doc;
 if(tab===0){
  const marker=el('',{'data-chatgpt-selection-message-id':'answer-2'});
  const content=el('answer',{}, {'[data-chatgpt-selection-message-id]':[marker]});
  const user=el('hello\nCopy Edit',{}, {'.whitespace-pre-wrap':ambiguous?[el('hello'),el('other')]:[el('hello')]});
  const state=el('',{'data-talvt-turn-state':mode==='partial'?'streaming':'complete'});
  const extra=el('extra',{}, {'[data-chatgpt-selection-message-id]':[mode==='alternatives'?el('',{'data-chatgpt-selection-message-id':'other'}):marker]});
  const fallback=el('answer',{'data-message-author-role':'assistant','data-message-id':'answer-2'});
  const bodies=mode==='no-body'||mode==='fallback'?[]:mode==='multi'||mode==='alternatives'?[content,extra]:[content];
  const turn=el('',{'data-turn-key':'post-2'}, {'[data-response-body]':bodies,'[data-message-author-role="assistant"]':mode==='fallback'?[fallback]:[],'[data-talvt-turn-state]':[state],'[data-search-result-target]':[user]});
  doc=el('',{}, {'[data-thread-scroll-footer]':restricted&&!withComposer?[]:[scope],'[data-virtualized-turn]':[turn]});
  if(restricted)doc.body=el('一時的な制限により、このチャットを読み込めません。 しばらくしてからもう一度試してください。');
 }else{
  const bubble=el('hello Copy',{}, {'p.whitespace-pre-wrap':ambiguous?[el('hello'),el('other')]:[el('hello')]});
  const warning=el('配信が確認されていません');
  const user=el('hello Copy Edit',{'data-message-role':'user','data-message-id':'user-2'},{'.bg-chat-user-bubble':[bubble],'span.text-text-destructive':mode==='delivery-unconfirmed'||mode==='old-warning'?[warning]:mode==='other-warning'?[el('別の警告')]:[]});
  const extra=el('old',{'data-message-role':'assistant','data-message-turn-id':'old-turn'},{'[data-hatch-assistant-message-body]':[el('old')]});
  const reply=el('',{'data-message-role':'assistant','data-message-id':'answer-2',...(mode==='plain'?{}:{'data-message-turn-id':'turn-2'})},{'[data-hatch-assistant-message-body]':[el('answer')]});
  const file=el('',{'data-message-role':'assistant','data-message-id':'file-2','data-message-turn-id':'turn-2',...(mode==='busy'?{'aria-busy':'true'}:{})},{'[data-testid="hatch-chat-attachment-presentation-file"]':[el()]});
  const previous=el('old prompt',{'data-message-role':'user','data-message-id':'user-1'});
  const rows=mode==='delivery-unconfirmed'||mode==='other-warning'?[previous,extra,user]:mode==='old-warning'?[previous,extra,user,reply]:mode==='rebound'?[previous,extra,user,reply]:mode==='plain'?[user,extra,reply]:mode==='file-only'?[user,extra,file]:mode==='busy'?[user,extra,file,reply]:[user,extra,reply,file];
  const log=el('',{}, {'[data-message-item][data-message-role]':rows});
  doc=el('',{}, {'[data-hatch-composer-root]':[scope],'[role="log"]':[log]});
 }
 return vm.runInNewContext(code,{location:{protocol:'https:',port:'',hostname:tab===0?'chatgpt.com':'muse.ai'},document:doc,window:{getSelection:()=>''},getComputedStyle:()=>({visibility:'visible',flexDirection:'column'})});
}
const result=run();
assert.equal(result.status,'ok');assert.equal(result.text,'answer');assert.equal(result.user,'hello');
assert.equal(result.userSource,tab===0?'gpt_text':'muse_paragraph');
if(tab===1){
 assert.equal(result.userId,'user-2');
 const failed=run(false,false,false,'delivery-unconfirmed');assert.equal(failed.status,'delivery_unconfirmed');assert.equal(failed.marker,'user-2');assert.equal(failed.lastRole,'user');
 assert.equal(run(false,false,false,'other-warning').status,'no_reply');
 assert.equal(run(false,false,false,'old-warning').status,'ok');
 const rebound=run(false,false,false,'rebound');assert.equal(rebound.status,'ok');assert.equal(rebound.musePriorUserId,'user-1');assert.equal(rebound.museAdjacent,true);assert.equal(rebound.museUnique,true);assert.deepEqual(Array.from(rebound.museUserIds),['user-1','user-2']);
 const grouped=run(false,false,false,'group');
 assert.equal(grouped.status,'ok');assert.equal(grouped.text,'answer\n\n[成果物カード 1件（ファイル未転送）]');
 assert.equal(grouped.id,'muse-turn:turn-2');assert.equal(grouped.userId,'user-2');assert.equal(grouped.artifactCount,1);assert.equal(grouped.groupItems,2);
 const file=run(false,false,false,'file-only');assert.equal(file.status,'ok');assert.equal(file.text,'[成果物カード 1件（ファイル未転送）]');
 const busy=run(false,false,false,'busy');assert.equal(busy.status,'generating');assert.equal(busy.progressChars,undefined);assert.equal(busy.text,undefined);
}
assert.equal(run(true).user,'');
if(tab===0){
 assert.equal(run(false,true).status,'service_restricted');assert.equal(run(false,true,true).status,'ok');
 const multiple=run(false,false,false,'multi');assert.equal(multiple.status,'ok');assert.equal(multiple.text,'answer\n\nextra');assert.equal(multiple.id,'answer-2');assert.equal(multiple.userId,'post-2');
 assert.equal(run(false,false,false,'alternatives').status,'response_ambiguous');
 assert.equal(run(false,false,false,'fallback').text,'answer');
 assert.equal(run(false,false,false,'no-body').status,'response_missing');
 const busy=run(false,false,false,'busy');assert.equal(busy.status,'generating');assert.equal(busy.progressChars,undefined);assert.equal(busy.text,undefined);
 const partial=run(false,false,false,'partial');assert.equal(partial.status,'turn_not_complete');assert.equal(partial.progressChars,undefined);assert.equal(partial.text,undefined);
}
console.log('PASS auto prompt fixture',tab);
