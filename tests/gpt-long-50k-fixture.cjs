const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8');
const body=Array.from({length:100},(_,i)=>'段落'+i+' '+'長文の検証。'.repeat(85)).join('\n\n');
assert.ok(body.length>=50000);
const el=(attrs={},extra={})=>({isConnected:true,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,...extra});
function run(text){
 let clicks=0;
 const nodes=text.split('\n').map(t=>t?{nodeType:1,tagName:'P',childNodes:[{nodeType:3,nodeValue:t}]}:{nodeType:1,tagName:'P',hasAttribute:k=>k==='data-empty-paragraph',childNodes:[{nodeType:1,tagName:'BR'}]});
 const editor=el({}, {isContentEditable:true,innerText:text.replace(/\n/g,'\n\n'),childNodes:nodes});
 const button=el({'aria-label':'送信'},{click:()=>clicks++});
 const scope=el({}, {querySelectorAll:s=>s==='button'?[button]:[editor]});
 const result=vm.runInNewContext(code,{location:{protocol:'https:',port:'',hostname:'chatgpt.com'},document:{querySelectorAll:()=>[scope]},getComputedStyle:()=>({visibility:'visible'})});
 return {status:result.status,match:result.match,clicks};
}
assert.deepEqual(run(body),{status:'sent_click',match:'paragraphs',clicks:1});
assert.deepEqual(run(body.slice(0,-1)),{status:'draft_changed',match:'none',clicks:0});
console.log('PASS GPT 50k multiline and one-character truncation protection');
