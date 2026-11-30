package com.colosseum.arena;
import org.json.JSONObject;

/** Approved relay scripts; autoRead is used only in an explicitly started bounded live test. */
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
   const scopes=list(document,"""+(tab==0?"'[data-thread-scroll-footer]'":"'[data-hatch-composer-root]'")+"""
   );
   const editorSelector="""+(tab==0?"'[data-composer-markdown][role=\"textbox\"][contenteditable=\"true\"], [data-composer-input] [role=\"textbox\"][contenteditable=\"true\"]'":"'textarea,[role=\"textbox\"][contenteditable=\"true\"]'")+"""
   ;
   const matching=scopes.filter(e=>list(e,editorSelector).some(usable));
   const scope=matching.length===1?matching[0]:matching.length===0&&scopes.length===1?scopes[0]:null;
   const scopeCount=scopes.length,matchingCount=matching.length;
   const busy=()=>Boolean(scope&&list(scope,'button').some(stopping));
   """;
 }
 static String read(int tab,boolean selectedOnly){return readMode(tab,selectedOnly,false);}
 static String autoRead(int tab){return readMode(tab,false,true);}
 private static String readMode(int tab,boolean selectedOnly,boolean auto){
  return prelude(tab)+"const selectedOnly="+selectedOnly+";const auto="+auto+";"+"""
   if(!scope)return {status:'composer_missing',count:matchingCount,scopes:scopeCount};
   if(busy())return {status:'generating'};
   const chosen=String(window.getSelection()||'').trim();
   if(!auto&&chosen)return {status:'ok',text:chosen,kind:'selection'};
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
   const users=auto?list(last,'[data-search-result-target]').filter(e=>!e.closest('[data-response-body]')):[];
   const user=users.length===1?norm(users[0].innerText):'';
   const marker=bodies[0].querySelector('[data-chatgpt-selection-message-id]');
   return text?{status:'ok',text,kind:'candidate',id:marker?.getAttribute('data-chatgpt-selection-message-id')||'',user}:{status:'no_reply'};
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
   const previous=items[items.length-2];
   const user=auto&&previous?.getAttribute('data-message-role')==='user'?norm(previous.innerText):'';
   return text?{status:'ok',text,kind:'candidate',id:last.getAttribute('data-message-id')||'',user}:{status:'no_reply'};
   """)+"})()";
 }
 static String write(int tab,String body,boolean send){
  return prelude(tab)+"const body="+JSONObject.quote(body)+";const send="+send+";"+"""
   if(!scope)return {status:'composer_missing',count:matchingCount,scopes:scopeCount};
   if(busy())return {status:'generating'};
   const fields=list(scope,editorSelector).filter(usable);
   if(fields.length!==1)return {status:'composer_ambiguous',count:fields.length,scopes:scopeCount,matching:matchingCount};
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
   return {status:'filled'};
   """+"})()";
 }
 // One check per invocation; Java owns the bounded wait and issues at most one click.
 static String sendPrepared(int tab,String body,boolean click){
  return prelude(tab)+"const body="+JSONObject.quote(body)+";const click="+click+";"+"""
   if(!scope)return {status:'composer_missing',count:matchingCount,scopes:scopeCount};
   if(busy())return {status:'generating'};
   const fields=list(scope,editorSelector).filter(usable);
   if(fields.length!==1)return {status:'composer_ambiguous',count:fields.length,scopes:scopeCount,matching:matchingCount};
   const el=fields[0];
   if(norm(el.isContentEditable?el.innerText:el.value)!==norm(body))return {status:'draft_changed'};
   const candidates=list(scope,'button').filter(e=>/^(send|send message|送信|メッセージを送信)$/i.test(label(e))||e.getAttribute('data-testid')==='send-button');
   const enabled=candidates.filter(usable);
   if(candidates.length>1||enabled.length>1)return {status:'send_ambiguous',count:candidates.length,enabled:enabled.length};
   if(enabled.length!==1)return {status:'send_wait',count:candidates.length,enabled:enabled.length};
   if(!click)return {status:'send_ready',count:1,enabled:1};
   enabled[0].click();
   return {status:'sent_click',count:1,enabled:1};
   """+"})()";
 }
}
