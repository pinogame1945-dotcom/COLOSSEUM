const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8'),mode=process.argv[3];
function run({home=false,stop=false,old=false,draft='',noFooter=false,duplicate=false,click=false}={}){
 const el=(attrs={},text='')=>({isConnected:true,id:attrs.id||'',value:'',innerText:text,disabled:false,readOnly:false,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,querySelectorAll:()=>[],closest:()=>null,contains:()=>true,click:()=>{throw Error('unexpected click')}});
 const editor=el();editor.value=draft;
 const form=el(),button=el({'data-testid':'chat-submit'}),halt=el({'data-testid':'composer-stop'});
 form.querySelectorAll=s=>s.includes('textarea')?[editor]:s.includes('composer-stop')?(stop?[halt]:[]):s.includes('chat-submit')?(draft?[button]:[]):[];
 const user=el({'data-testid':'user-message'}),answer=el({'data-testid':'assistant-message'}),u=el({id:'user-uuid'}),a=el({id:duplicate?'user-uuid':'answer-uuid'}),row=el(),body=el({},'reply'),bubble=el({},'hello'),footer=el();
 user.closest=s=>s==='[id]'?u:row;answer.closest=s=>s==='[id]'?a:row;user.querySelectorAll=()=>[bubble];answer.querySelectorAll=()=>[body];a.querySelectorAll=()=>noFooter?[]:[footer];
 let clicks=0;button.click=()=>{if(!click)throw Error('unexpected click');clicks++;};
 const log=el({'aria-busy':'false'});log.querySelectorAll=()=>old?[answer,user]:[user,answer];
 const document=el();document.readyState='complete';document.querySelectorAll=s=>s==='form[data-composer]'?[form]:s.startsWith('[data-testid="chat-transcript-scroller"]')?(home?[]:[log]):home?[]:[user,answer];
 const result=vm.runInNewContext(code,{document,location:{protocol:'https:',hostname:'grok.com',port:'',pathname:home?'/':'/c/12345678-1234-1234-1234-123456789abc',search:'',hash:''},getComputedStyle:()=>({visibility:'visible',flexDirection:'column'})});assert.equal(clicks,click&&result.status==='sent_click'?1:0);return result;
}
if(mode==='auto'){assert.equal(run().status,'ok');assert.equal(run().text,'reply');assert.equal(run({stop:true}).status,'generating');assert.equal(run({old:true}).status,'no_reply');assert.equal(run({noFooter:true}).status,'response_missing');assert.equal(run({duplicate:true}).status,'response_ambiguous');}
if(mode==='blank'){assert.equal(run({home:true}).status,'blank');assert.equal(run({home:true,draft:'hi'}).reason,'draft_exists');assert.notEqual(run().status,'blank');}
if(mode==='restore')assert.equal(run().status,'restored');
if(mode==='posted'){assert.equal(run().marker,'user-uuid');assert.equal(run().user,'hello');}
if(mode==='prepared'){assert.equal(run({draft:'line 1\nline 2'}).status,'send_ready');assert.equal(run({draft:'different'}).status,'draft_changed');assert.equal(run({draft:'line 1\nline 2',stop:true}).status,'generating');}
if(mode==='click'){assert.equal(run({draft:'line 1\nline 2',click:true}).status,'sent_click');assert.equal(run({draft:'different',click:true}).status,'draft_changed');assert.equal(run({draft:'line 1\nline 2',stop:true,click:true}).status,'generating');}
console.log('PASS Grok',mode);
