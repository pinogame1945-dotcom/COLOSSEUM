const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8'),mode=process.argv[3];
const send=code.match(/const sendPath='([^']+)'/)[1],stop=code.match(/const stopPath='([^']+)'/)[1];
function run({home=false,icon='send',draft='',disabled=draft==='',noFooter=false,duplicate=false,old=false,away=false,click=false,foreign=false}={}){
 const el=(attrs={},text='')=>({isConnected:true,innerText:text,disabled:false,readOnly:false,localName:'div',classList:{contains:()=>false},getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,querySelectorAll:()=>[],closest:()=>null,contains:()=>false});
 class Textarea{get value(){return this._value||''}set value(v){this._value=v}}
 const editor=Object.assign(new Textarea(),el());editor.value=draft;let inputs=0;editor.dispatchEvent=()=>inputs++;
 const scope=el(),action=el(),svg=el(),shape=el({d:icon==='send'?send:icon==='stop'?stop:'M0 0Z'});
 shape.localName='path';svg.querySelectorAll=()=>[shape];action.querySelectorAll=()=>[svg];action.classList={contains:k=>k==='ds-button--disabled'&&disabled};let clicks=0;action.click=()=>{if(!click)throw Error('unexpected click');clicks++};
 editor.closest=()=>scope;scope.querySelectorAll=()=>[action];
 const log=el(),scroll=el();scroll.scrollHeight=1000;scroll.clientHeight=200;scroll.scrollTop=away?0:800;log.closest=()=>scroll;
 const user=el({'data-virtual-list-item-key':'u'}),answer=el({'data-virtual-list-item-key':duplicate?'u':'a'}),bubble=el(),span=el({},'hello'),body=el({},'reply'),footer=Array.from({length:7},()=>el());
 user.parentElement=log;answer.parentElement=log;bubble.querySelectorAll=()=>[span];
 user.querySelectorAll=s=>s.includes('collapsible')?[bubble]:[];
 answer.querySelectorAll=s=>s.includes('main-content')?[body]:s.includes('iconLabelTertiary')?(noFooter?[]:footer):[];
 log.querySelectorAll=()=>old?[answer,user]:[user,answer];
 const document=el();document.readyState='complete';document.querySelectorAll=s=>s==='textarea'?[editor]:s==='.ds-virtual-list-visible-items'?(home?[]:[log]):home?[]:[user,answer];
 const result=vm.runInNewContext(code,{document,location:{protocol:'https:',hostname:foreign?'other.test':'chat.deepseek.com',port:'',pathname:home?'/':'/a/chat/s/12345678-1234-1234-1234-123456789abc',search:'',hash:''},getComputedStyle:()=>({visibility:'visible',flexDirection:'column'}),HTMLTextAreaElement:Textarea,Event:class{}});
 assert.equal(clicks,click&&result.status==='sent_click'?1:0);
 if(mode==='write'&&result.status==='filled'){assert.equal(editor.value,'line 1\nline 2');assert.equal(inputs,1)}
 return result;
}
if(mode==='auto'){assert.equal(run().status,'ok');assert.equal(run().id,'a');assert.equal(run().userId,'u');assert.equal(run().text,'reply');assert.equal(run({icon:'stop'}).status,'generating');assert.equal(run({icon:'unknown'}).status,'action_unknown');assert.equal(run({noFooter:true}).status,'response_missing');assert.equal(run({duplicate:true}).status,'response_ambiguous');assert.equal(run({away:true}).status,'log_ambiguous');assert.equal(run({old:true}).status,'no_reply');}
if(mode==='blank'){assert.equal(run({home:true}).status,'blank');assert.equal(run({home:true,draft:'x'}).reason,'draft_exists');assert.notEqual(run().status,'blank');}
if(mode==='restore'){assert.equal(run().status,'restored');assert.notEqual(run({duplicate:true}).status,'restored');}
if(mode==='posted'){assert.equal(run().marker,'u');assert.equal(run().user,'hello');assert.equal(run({duplicate:true}).status,'unknown');}
if(mode==='prepared'||mode==='click'){const click=mode==='click';const draft='line 1\nline 2';assert.equal(run({draft,click}).status,click?'sent_click':'send_ready');assert.equal(run({draft,click,icon:'stop'}).status,'generating');assert.equal(run({draft,click,icon:'unknown'}).status,'action_unknown');assert.equal(run({draft,click,disabled:true}).status,'send_wait');assert.equal(run({draft:'different',click}).status,'draft_changed');assert.equal(run({draft,click,foreign:true}).status,'origin');}
if(mode==='write'){assert.equal(run({home:true}).status,'filled');assert.equal(run({draft:'existing'}).status,'draft_exists');assert.equal(run({icon:'stop'}).status,'generating');}
console.log('PASS DeepSeek',mode);
