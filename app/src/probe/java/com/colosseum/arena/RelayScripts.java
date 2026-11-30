package com.colosseum.arena;

import org.json.JSONObject;

/** Only called after a human gesture; no polling, background reads or recurring sends. */
final class RelayScripts {
 private static String origin(int tab){
  return tab==0?"(location.hostname==='chatgpt.com'||location.hostname==='www.chatgpt.com')":"(location.hostname==='muse.ai'||location.hostname.endsWith('.muse.ai'))";
 }
 static String read(int tab,boolean selectedOnly){
  return "(()=>{if(location.protocol!=='https:'||!"+origin(tab)+")return {status:'origin'};const chosen=String(window.getSelection()||'').trim();if(chosen)return {status:'ok',text:chosen};if("+selectedOnly+")return {status:'selection_required'};"+
   (tab==0?"""
   const nodes=Array.from(document.querySelectorAll('[data-message-author-role]'));
   const last=nodes.at(-1);
   if(!last||last.getAttribute('data-message-author-role')!=='assistant')return {status:'no_reply'};
   if(document.querySelector('button[data-testid="stop-button"],button[data-testid="stop-generating-button"]'))return {status:'generating'};
   const content=last.querySelector('.markdown')||last;
   const text=(content.innerText||'').trim();
   return text?{status:'ok',text}:{status:'no_reply'};
   """:"return {status:'selection_required'};")+"})()";
 }
 static String write(int tab,String body,boolean send){
  return "(()=>{if(location.protocol!=='https:'||!"+origin(tab)+")return {status:'origin'};const body="+JSONObject.quote(body)+";const send="+send+";"+"""
   const visible=e=>e&&e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
   const usable=e=>visible(e)&&!e.disabled&&!e.readOnly&&e.getAttribute('aria-disabled')!=='true';
   const unique=arr=>Array.from(new Set(arr.filter(usable)));
   const val=e=>e.isContentEditable?(e.innerText||''):(e.value||'');
   const normalized=s=>s.replace(/\\r\\n/g,'\\n').trim();
   const precise=unique(Array.from(document.querySelectorAll('#prompt-textarea,textarea[data-testid="prompt-textarea"],[contenteditable="true"][role="textbox"]')));
   const fallback=unique(Array.from(document.querySelectorAll('textarea,[contenteditable="true"]')));
   const fields=precise.length?precise:fallback;
   if(fields.length!==1)return {status:'composer_ambiguous'};
   const el=fields[0];
   if(val(el).trim())return {status:'draft_exists'};
   el.focus();
   if(el.isContentEditable){
     const range=document.createRange();range.selectNodeContents(el);range.collapse(false);
     const sel=window.getSelection();sel.removeAllRanges();sel.addRange(range);
     document.execCommand('insertText',false,body);
   }else{
     const proto=Object.getPrototypeOf(el);
     const setter=Object.getOwnPropertyDescriptor(proto,'value')?.set;
     if(!setter)return {status:'unsupported'};
     setter.call(el,body);
     el.dispatchEvent(new Event('input',{bubbles:true}));
   }
   if(normalized(val(el))!==normalized(body))return {status:'verify_failed'};
   if(!send)return {status:'filled'};
   const candidates=unique(Array.from(document.querySelectorAll('button[data-testid="send-button"],button[aria-label="Send message"],button[aria-label="Send"],button[aria-label="メッセージを送信"],button[aria-label="送信"]')));
   if(candidates.length!==1)return {status:'manual_send'};
   candidates[0].click();
   return {status:'sent_click'};
   """+"})()";
 }
}
