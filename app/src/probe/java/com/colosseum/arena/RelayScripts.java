package com.colosseum.arena;
import org.json.JSONObject;

/** Single explicitly approved operation only. No background or recurring relay. */
final class RelayScripts {
 private static String origin(int tab){
  return tab==0?"(location.hostname==='chatgpt.com'||location.hostname==='www.chatgpt.com')":"(location.hostname==='muse.ai'||location.hostname.endsWith('.muse.ai'))";
 }
 private static String prelude(int tab){
  return "(()=>{if(location.protocol!=='https:'||location.port&&location.port!=='443'||!"+origin(tab)+")return {status:'origin'};"+"""
   const visible=e=>e&&e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
   const usable=e=>visible(e)&&!e.disabled&&!e.readOnly&&e.getAttribute('aria-disabled')!=='true';
   const list=(root,s)=>Array.from(root.querySelectorAll(s)).filter(visible);
   const label=e=>(e.getAttribute('aria-label')||e.getAttribute('title')||'').trim();
   const stopping=e=>/^(stop|stop generating|stop generation|stop response|停止|回答を停止|生成を停止)$/i.test(label(e))||['stop-button','stop-generating-button'].includes(e.getAttribute('data-testid'));
   const norm=s=>String(s||'').replace(/\\r\\n/g,'\\n').trim();
   const scope=document.querySelector("""+(tab==0?"'[data-thread-scroll-footer]'":"' [data-hatch-composer-root]'".replace(" [","["))+"""
   );
   const busy=()=>Boolean(scope&&list(scope,'button').some(stopping));
   """;
 }
 static String read(int tab,boolean selectedOnly){
  return prelude(tab)+"const selectedOnly="+selectedOnly+";"+"""
   if(!scope)return {status:'composer_missing'};
   if(busy())return {status:'generating'};
   const chosen=String(window.getSelection()||'').trim();
   if(chosen)return {status:'ok',text:chosen,kind:'selection'};
   if(selectedOnly)return {status:'selection_required'};
   """+(tab==0?"""
   const turns=list(document,'[data-virtualized-turn]');
   if(!turns.length)return {status:'turn_missing'};
   const last=turns[turns.length-1];
   const bodies=list(last,'[data-response-body]');
   if(bodies.length!==1)return {status:'response_ambiguous'};
   const state=last.querySelector('[data-talvt-turn-state]');
   if(!state||state.getAttribute('data-talvt-turn-state')!=='complete')return {status:'turn_not_complete'};
   const text=norm(bodies[0].innerText);
   const marker=bodies[0].querySelector('[data-chatgpt-selection-message-id]');
   return text?{status:'ok',text,kind:'candidate',id:marker?.getAttribute('data-chatgpt-selection-message-id')||''}:{status:'no_reply'};
   """:"""
   const logs=list(document,'[role="log"]');
   if(logs.length!==1)return {status:'log_ambiguous'};
   const log=logs[0];
   if(getComputedStyle(log).flexDirection==='column-reverse')return {status:'order_ambiguous'};
   const items=list(log,'[data-message-item][data-message-role]');
   if(!items.length)return {status:'turn_missing'};
   const last=items[items.length-1];
   if(last.getAttribute('data-message-role')!=='assistant')return {status:'no_reply'};
   if(list(last,'[data-hatch-markdown-streaming="true"],[aria-busy="true"]').length)return {status:'generating'};
   const bodies=list(last,'[data-hatch-assistant-message-body]');
   if(!bodies.length)return {status:'response_missing'};
   const text=norm(bodies.map(e=>e.innerText||'').join('\\n\\n'));
   return text?{status:'ok',text,kind:'candidate',id:last.getAttribute('data-message-id')||''}:{status:'no_reply'};
   """)+"})()";
 }
 static String write(int tab,String body,boolean send){
  return prelude(tab)+"const body="+JSONObject.quote(body)+";const send="+send+";"+"""
   if(!scope)return {status:'composer_missing'};
   if(busy())return {status:'generating'};
   const fields=list(scope,"""+(tab==0?"'[data-composer-input] [role=\"textbox\"][contenteditable=\"true\"]'":"'textarea,[role=\"textbox\"][contenteditable=\"true\"]'")+"""
   ).filter(usable);
   if(fields.length!==1)return {status:'composer_ambiguous',count:fields.length};
   const el=fields[0];
   const val=()=>norm(el.isContentEditable?el.innerText:el.value);
   if(val())return {status:'draft_exists'};
   el.focus();
   if(el.isContentEditable){
    const range=document.createRange();range.selectNodeContents(el);range.collapse(false);
    const sel=window.getSelection();sel.removeAllRanges();sel.addRange(range);
    document.execCommand('insertText',false,body);
   }else{
    const setter=Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value')?.set;
    if(!setter)return {status:'unsupported'};
    setter.call(el,body);el.dispatchEvent(new Event('input',{bubbles:true}));
   }
   if(!el.isConnected||val()!==norm(body))return {status:'verify_failed'};
   if(!send)return {status:'filled'};
   const candidates=list(scope,'button').filter(e=>usable(e)&&/^(send|send message|送信|メッセージを送信)$/i.test(label(e)));
   if(candidates.length!==1)return {status:'manual_send',count:candidates.length};
   candidates[0].click();
   return {status:'sent_click'};
   """+"})()";
 }
}
