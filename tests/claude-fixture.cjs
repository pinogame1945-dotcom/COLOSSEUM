const fs=require('fs'),vm=require('vm'),assert=require('assert');
const src=fs.readFileSync(process.argv[2],'utf8'),mode=process.argv[3];
const thread='/chat/12345678-1234-1234-1234-123456789abc';
function test({home=false,busy=false,draft='',tail=true,body=true,footer=true,engine=false,mixed=false,nested=false,streaming=false,missingID=false,multipleButtons=false,disabled=false,latestUser=false,wrongHost=false,paragraphs=null,display='prompt',attachment=false}={}){
 let clicked=0;
 function el(attrs={},text='',selectors={}){
  return {isConnected:true,disabled:false,readOnly:false,innerText:text,childNodes:[],getAttribute:k=>Object.hasOwn(attrs,k)?attrs[k]:null,hasAttribute:k=>Object.hasOwn(attrs,k),getClientRects:()=>[{}],querySelectorAll:s=>selectors[s]||[],closest:()=>null,contains:()=>false,focus:()=>{},click:()=>{clicked++}};
 }
 const button=el({'data-testid':'chat-input-send'});button.disabled=disabled;
 const composer=el({},'',{'[data-busy],[data-stop-arm]':busy?[el()]:[],'button[data-testid="chat-input-send"]':draft?(multipleButtons?[button,el()]:[button]):[]});
 const editor=el({'data-testid':'chat-input',contenteditable:'true'},draft);editor.closest=s=>s==='[data-composer-card-holder]'?composer:null;
 const pp=(paragraphs||[]).map(({raw,rendered=raw,children=null})=>Object.assign(el({},rendered),{textContent:raw,nodeType:1,tagName:'P',childNodes:children||[{nodeType:3,nodeValue:raw}]}));
 const user=el({'id':'user-stable-1'},display,{'p.whitespace-pre-wrap.break-words':pp,'[data-testid="file-thumbnail"]':attachment?[el()]:[]});
 const legacy=el({},'reply'),markdown=el({},'engine reply'),second=el({},'next block');
 if(nested)legacy.contains=x=>x===markdown;
 const roots=mixed?[legacy,markdown,second]:engine?[markdown,second]:body?[legacy]:[];
 const response=el(missingID?{}:{id:'assistant-stable-1','data-is-streaming':streaming?'true':'false'},'',{'[data-perf-reply-text], [data-transcript-engine-root] .standard-markdown':roots,'[data-testid="message-actions"]':footer===2?[el(),el()]:footer?[el()]:[]});
 const old=el({},'',{'[data-testid="user-message"]':[el({id:'old-user'},'old prompt')]});
 const oldA=el({},'',{'[data-testid="assistant-message"]':[el({id:'old-assistant'},'old reply')]});
 const userRow=el(latestUser&&tail?{'data-last-message':''}:{},'',{'[data-testid="user-message"]':[user]});
 const replyRow=el(tail?{'data-last-message':''}:{},'',{'[data-testid="assistant-message"]':[response]});
 const rows=home?[]:latestUser?[old,oldA,userRow]:[old,oldA,userRow,replyRow];
 const log=el({},'',{'[data-testid="transcript-row"]':rows,'[data-testid="assistant-message"][data-busy],[data-testid="assistant-message"][data-is-streaming="true"]':busy?[response]:[]});
 const doc=el({},'',{'[data-testid="chat-input"][contenteditable="true"]':[editor],'[data-testid="transcript-list"]':home?[]:[log],'[data-testid="transcript-row"],[data-testid="user-message"],[data-testid="assistant-message"]':rows});
 doc.readyState='complete';
 doc.createRange=()=>({selectNodeContents:()=>{},collapse:()=>{}});
 doc.execCommand=(cmd,unused,v)=>{assert.equal(cmd,'insertText');editor.innerText=v;return true;};
 const result=vm.runInNewContext(src,{location:{protocol:'https:',hostname:wrongHost?'example.com':'claude.ai',port:'',pathname:home?'/new':thread,search:'',hash:''},document:doc,getComputedStyle:()=>({visibility:'visible',flexDirection:'column'}),window:{getSelection:()=>({removeAllRanges:()=>{},addRange:()=>{}})}});
 return {result,clicked};
}
const status=(o)=>test(o).result.status;
if(mode==='blank'){assert.equal(status({home:true}),'blank');assert.equal(test({home:true,draft:'manual'}).result.reason,'draft_exists');assert.equal(status(),'not_blank');}
if(mode==='restore'){assert.equal(status(),'restored');assert.equal(status({tail:false}),'turn_missing');}
if(mode==='posted'){assert.equal(test().result.marker,'user-stable-1');assert.equal(test({latestUser:true}).result.user,'prompt');assert.equal(status({tail:false}),'unknown');}
if(mode==='destination'){assert.equal(test({body:false,footer:false}).result.marker,'user-stable-1');assert.equal(status({busy:true}),'generating');assert.equal(status({tail:false}),'turn_missing');}
if(mode==='auto'){const r=test().result;assert.equal(r.status,'ok');assert.equal(r.id,'assistant-stable-1');assert.equal(r.userId,'user-stable-1');assert.equal(r.text,'reply');assert.equal(status({busy:true}),'generating');assert.equal(status({tail:false}),'turn_missing');assert.equal(status({latestUser:true}),'no_reply');assert.equal(status({body:false}),'response_missing');assert.equal(status({footer:false}),'ok');assert.equal(status({footer:2}),'ok');assert.equal(status({streaming:true}),'generating');assert.equal(test({body:false,engine:true,footer:false}).result.text,'engine reply\n\nnext block');assert.equal(test({mixed:true,nested:true}).result.text,'reply\n\nnext block');assert.equal(test({mixed:true}).result.text,'reply\n\nengine reply\n\nnext block');assert.equal(test({body:false}).result.reason,'assistant_body_missing');assert.equal(status({missingID:true}),'response_ambiguous');}
if(mode==='write'){assert.equal(status({home:true}),'filled');assert.equal(status({draft:'manual'}),'draft_exists');assert.equal(status({draft:'line 1\nline 2'}),'filled');assert.equal(status({busy:true}),'generating');assert.equal(test().clicked,0);}
if(mode==='prepared'||mode==='click'){const draft='line 1\nline 2';const r=test({draft});assert.equal(r.result.status,mode==='click'?'sent_click':'send_ready');assert.equal(r.clicked,mode==='click'?1:0);assert.equal(status({draft:'wrong'}),'draft_changed');assert.equal(status({draft,disabled:true}),'send_wait');assert.equal(status({draft,multipleButtons:true}),'send_ambiguous');assert.equal(status({draft,busy:true}),'generating');}
if(mode==='posted'||mode==='auto'){
 const card=test({display:'',attachment:true}).result;assert.equal(card.status,mode==='posted'?'posted':'ok');assert.equal(card.userSource,'claude_attachment');assert.equal(card.userId,'user-stable-1');assert.equal(card.attachmentCount,1);
 const raw='【未共有の会話履歴】\n'+('議論の内容 ABC 123\n\n'.repeat(400))+'@Claude';
 const r=test({display:'UI label\n'+raw.replace(/ /g,''),paragraphs:[{raw,rendered:raw.replace(/ /g,'') }]}).result;
 assert.equal(r.user,raw);assert.equal(r.userRaw,raw);assert.equal(r.userStructural,raw);assert.equal(r.userParts,1);assert.equal(r.userSource,'claude_paragraph_raw');assert.notEqual(r.userDisplay,raw);
 const hard=test({display:'one two',paragraphs:[{raw:'onetwo',rendered:'one\ntwo',children:[{nodeType:3,nodeValue:'one'},{nodeType:1,tagName:'BR'},{nodeType:3,nodeValue:'two'}]}]}).result;
 assert.equal(hard.userRaw,'onetwo');assert.equal(hard.userStructural,'one\ntwo');
 const multi=test({display:'a b',paragraphs:[{raw:'a'},{raw:'b'}]}).result;assert.equal(multi.userRaw,'a\nb');assert.equal(multi.userParts,2);
}
assert.equal(status({wrongHost:true}),'origin');
console.log('PASS Claude '+mode);
