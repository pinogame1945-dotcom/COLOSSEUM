package com.colosseum.arena;
import org.json.JSONObject;
/** DeepSeek device-observed DOM. Unknown structure fails closed. */
final class DeepSeekScripts{
 private static String run(String body){return """
 (()=>{if(location.protocol!=='https:'||location.hostname!=='chat.deepseek.com'||location.port&&location.port!=='443')return {status:'origin'};
 const visible=e=>e&&e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
 const list=(r,s)=>Array.from(r.querySelectorAll(s)).filter(visible);
 const norm=s=>String(s||'').replace(/\\r\\n/g,'\\n').trim();
 const home=location.pathname==='/'&&!location.search&&!location.hash;
 const thread=/^\\/a\\/chat\\/s\\/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\\/?$/.test(location.pathname)&&!location.search&&!location.hash;
 const fields=list(document,'textarea'),editor=fields.length===1&&!fields[0].disabled&&!fields[0].readOnly?fields[0]:null;
 const scope=editor?.closest('._020ab5b');
 const actions=scope?list(scope,'[role="button"].ds-button--primary.ds-button--filled.ds-button--circle'):[];
 const action=actions.length===1?actions[0]:null;
 const sendPath='M8.3125 0.980206C8.66767 1.05312 8.97902 1.2042 9.2627 1.43235C9.48724 1.613 9.73029 1.85795 9.97949 2.10716L14.707 6.8347L13.293 8.24876L9 3.95579V15.0417H7V3.95579L2.70703 8.24876L1.29297 6.8347L6.02051 2.10716C6.26971 1.85795 6.51277 1.613 6.7373 1.43235C6.97662 1.23988 7.28445 1.04404 7.6875 0.980206C7.8973 0.947029 8.1031 0.955183 8.3125 0.980206Z';
 const stopPath='M2 4.88C2 3.68009 2 3.08013 2.30557 2.65954C2.40426 2.52371 2.52371 2.40426 2.65954 2.30557C3.08013 2 3.68009 2 4.88 2H11.12C12.3199 2 12.9199 2 13.3405 2.30557C13.4763 2.40426 13.5957 2.52371 13.6944 2.65954C14 3.08013 14 3.68009 14 4.88V11.12C14 12.3199 14 12.9199 13.6944 13.3405C13.5957 13.4763 13.4763 13.5957 13.3405 13.6944C12.9199 14 12.3199 14 11.12 14H4.88C3.68009 14 3.08013 14 2.65954 13.6944C2.52371 13.5957 2.40426 13.4763 2.30557 13.3405C2 12.9199 2 12.3199 2 11.12V4.88Z';
 const icon=()=>{if(!action)return 'unknown';const svgs=action.querySelectorAll('svg');if(svgs.length!==1)return 'unknown';const shapes=svgs[0].querySelectorAll('path,rect,circle,line,polyline,polygon,ellipse,use,image,foreignObject');if(shapes.length!==1||shapes[0].localName!=='path')return 'unknown';const d=shapes[0].getAttribute('d');return d===sendPath?'send':d===stopPath?'stop':'unknown';};
 const disabled=()=>!action||action.disabled||action.classList.contains('ds-button--disabled')||action.getAttribute('aria-disabled')==='true';
 const logs=list(document,'.ds-virtual-list-visible-items');
 const log=logs.length===1?logs[0]:null;
 const scroller=log?.closest('.ds-virtual-list');
 const tail=()=>!!(log&&scroller&&getComputedStyle(scroller).flexDirection!=='column-reverse'&&getComputedStyle(log).flexDirection!=='column-reverse'&&scroller.scrollHeight-scroller.clientHeight-scroller.scrollTop<=80);
 const rows=()=>log?list(log,'[data-virtual-list-item-key]'):[];
 const key=e=>e.getAttribute('data-virtual-list-item-key')||'';
 const unique=a=>a.every(e=>key(e)&&e.parentElement===log)&&new Set(a.map(key)).size===a.length;
 const part=(e,s)=>list(e,s);
 const users=e=>part(e,'.ds-message .ds-collapsible-text');
 const answers=e=>part(e,'.ds-message .ds-assistant-message-main-content');
 const role=e=>users(e).length===1&&answers(e).length===0?'user':answers(e).length===1&&users(e).length===0?'assistant':'unknown';
 const userData=e=>{if(role(e)!=='user')return null;const p=users(e)[0],sp=part(p,'div > span');if(sp.length!==1)return null;const user=norm(sp[0].innerText);return user?{user,userId:key(e)}:null;};
 const complete=e=>{const b=answers(e)[0];return b&&part(e,'[role="button"].ds-button--iconLabelTertiary').filter(x=>!b.contains(x)).length>=5;};
 """+body+"})()";}
 static String blank(){return run("""
 if(document.readyState!=='complete'||!editor||icon()==='unknown')return {status:'not_ready',reason:'composer_missing'};
 if(!home||icon()!=='send')return {status:'not_blank',reason:'not_new_route'};
 if(norm(editor.value))return {status:'not_blank',reason:'draft_exists'};
 const turns=document.querySelectorAll('.ds-message,[data-virtual-list-item-key],.ds-virtual-list-visible-items').length;
 return !turns&&disabled()?{status:'blank',turns:0,editors:1}:{status:'not_blank',reason:'existing_messages_or_action',turns};
 """);}
 static String restore(){return run("""
 if(document.readyState!=='complete'||!editor||!thread)return {status:'document_loading'};
 const a=rows();if(!tail()||!a.length||!unique(a)||role(a[a.length-1])==='unknown')return {status:'turn_missing'};
 return {status:'restored',turns:a.length,lastRole:role(a[a.length-1])};
 """);}
 static String posted(){return run("""
 if(!thread||!tail())return {status:'unknown'};
 const a=rows();if(!a.length||!unique(a))return {status:'unknown'};
 const last=a[a.length-1],e=role(last)==='user'?last:role(last)==='assistant'&&a.length>=2?a[a.length-2]:null;
 const u=e&&userData(e);return u?{status:'posted',marker:u.userId,user:u.user}:{status:'unknown'};
 """);}
 static String read(){return run(RelayScripts.progressFunction()+"""
 if(!editor)return {status:'composer_missing'};
 if(icon()==='stop'){const a=rows(),e=a[a.length-1];return {status:'generating',progressChars:e?progressChars(answers(e)):0};}
 const diag=()=>({diagThread:thread,diagTail:tail(),diagLogs:logs.length,diagGap:scroller?Math.round(scroller.scrollHeight-scroller.clientHeight-scroller.scrollTop):-1,diagActions:actions.length,diagIcon:icon(),diagRows:rows().length,diagReverse:!!(scroller&&log&&(getComputedStyle(scroller).flexDirection==='column-reverse'||getComputedStyle(log).flexDirection==='column-reverse'))});
 if(icon()!=='send')return {status:'action_unknown',...diag()};
 if(!thread||!tail())return {status:'log_ambiguous',reason:'route_or_virtual_tail',...diag()};
 const a=rows(),n=a.length;if(n<2)return {status:'turn_missing'};
 if(!unique(a))return {status:'response_ambiguous',reason:'row_keys'};
 const e=a[n-1],u=userData(a[n-2]);
 if(role(e)!=='assistant'||!u)return {status:'no_reply',lastRole:role(e),turns:n};
 if(!complete(e))return {status:'response_missing',reason:'footer',turns:n};
 const text=norm(answers(e)[0].innerText);
 return text?{status:'ok',kind:'candidate',id:key(e),text,...u,userSource:'deepseek_collapsible',userCount:1,userParts:1,lastRole:'assistant',turns:n}:{status:'no_reply'};
 """);}
 static String write(String value){return run("const body="+JSONObject.quote(value)+";"+"""
 if(!editor||!home&&!thread)return {status:'composer_missing'};
 if(icon()==='stop')return {status:'generating'};
 if(icon()!=='send')return {status:'action_unknown'};
 if(norm(editor.value))return {status:'draft_exists'};
 if(!disabled()||!norm(body))return {status:'action_unknown'};
 const setter=Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value')?.set;if(!setter)return {status:'unsupported'};
 setter.call(editor,body);editor.dispatchEvent(new Event('input',{bubbles:true}));
 return {status:editor.isConnected&&norm(editor.value)===norm(body)?'filled':'verify_pending'};
 """);}
 static String send(String value,boolean click){return run("const body="+JSONObject.quote(value)+";const click="+click+";"+"""
 if(!editor||!home&&!thread)return {status:'composer_missing'};
 if(icon()==='stop')return {status:'generating'};
 if(icon()!=='send')return {status:'action_unknown'};
 if(!norm(body)||norm(editor.value)!==norm(body))return {status:'draft_changed'};
 if(disabled())return {status:'send_wait'};
 if(click)action.click();return {status:click?'sent_click':'send_ready',count:1,enabled:1,match:'display'};
 """);}
}
