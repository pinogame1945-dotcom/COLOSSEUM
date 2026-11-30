const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const code=fs.readFileSync(process.argv[2],'utf8');
const a='段落'+'長文の検証。'.repeat(75),b='次の段落。'.repeat(75);
const el=(attrs={},extra={})=>({isConnected:true,getClientRects:()=>[{}],getAttribute:k=>attrs[k]??null,...extra});
const p=t=>({nodeType:1,tagName:'P',childNodes:t?[{nodeType:3,nodeValue:t}]:[{nodeType:1,tagName:'BR',classList:{contains:k=>k==='ProseMirror-trailingBreak'}}]});
function run(wrong){
 let clicks=0;
 const editor=el({}, {isContentEditable:true,innerText:a+'\n\n\n\n'+b,childNodes:[p(a),p(''),p(wrong?b+'違':b)]});
 const send=el({'aria-label':'送信'},{click:()=>clicks++});
 const scope=el({}, {querySelectorAll:s=>s==='button'?[send]:[editor]});
 const r=vm.runInNewContext(code,{location:{protocol:'https:',port:'',hostname:'chatgpt.com'},document:{querySelectorAll:()=>[scope]},getComputedStyle:()=>({visibility:'visible'})});
 return {status:r.status,clicks,match:r.match};
}
assert.deepEqual(run(false),{status:'sent_click',clicks:1,match:'paragraphs'});
assert.deepEqual(run(true),{status:'draft_changed',clicks:0,match:'none'});
console.log('PASS long multiline draft');
