package com.colosseum.arena;
import org.json.JSONObject;
/** Grok-specific UI adapter, based on device snapshots. No network or account access. */
final class GrokScripts{
 private static String run(String body){return """
 (()=>{if(location.protocol!=='https:'||location.hostname!=='grok.com'||location.port&&location.port!=='443')return {status:'origin'};
 const visible=e=>e&&e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
 const list=(r,s)=>Array.from(r.querySelectorAll(s)).filter(visible);
 const norm=s=>String(s||'').replace(/\\r\\n/g,'\\n').trim();
 const forms=list(document,'form[data-composer]');
 const scope=forms.length===1?forms[0]:null;
 const fields=scope?list(scope,'[data-composer-field] textarea').filter(e=>!e.disabled&&!e.readOnly&&e.getAttribute('aria-disabled')!=='true'):[];
 const editor=fields.length===1?fields[0]:null;
 const logs=list(document,'[data-testid="chat-transcript-scroller"][role="log"]');
 const log=logs.length===1?logs[0]:null;
 const busy=()=>!!(scope&&list(scope,'[data-testid="composer-stop"]').length||log&&log.getAttribute('aria-busy')==='true');
 const home=location.pathname==='/'&&!location.search&&!location.hash;
 const thread=/^\\/c\\/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\\/?$/.test(location.pathname);
 const items=()=>log?list(log,'[data-testid="user-message"],[data-testid="assistant-message"]'):[];
 const role=e=>e.getAttribute('data-testid')==='user-message'?'user':'assistant';
 const holder=e=>{const row=e.closest('[data-plane-row]'),id=e.closest('[id]');if(!row||!id||!row.contains(id)||id===e||!id.id||id.id.startsWith('base-ui-')||id.id.startsWith('_r_'))return null;return id;};
 const userData=e=>{const p=list(e,'[data-bubble-text]'),id=holder(e);return p.length===1&&id&&norm(p[0].innerText)?{user:norm(p[0].innerText),userId:id.id}:null;};
 const orderOK=()=>log&&getComputedStyle(log).flexDirection!=='column-reverse';
 """+body+"})()";}
 static String blank(){return run("""
 if(document.readyState!=='complete'||!editor)return {status:'not_ready',reason:'composer_missing'};
 if(!home||busy())return {status:'not_blank',reason:'not_new_route'};
 if(norm(editor.value))return {status:'not_blank',reason:'draft_exists'};
 const turns=document.querySelectorAll('[data-testid="user-message"],[data-testid="assistant-message"],[data-plane-row],[data-testid="chat-transcript-scroller"]').length;
 return turns?{status:'not_blank',reason:'existing_messages',turns}:{status:'blank',turns:0,editors:1};
 """);}
 static String restore(){return run("""
 if(document.readyState!=='complete'||!editor||!thread)return {status:'document_loading'};
 if(!orderOK())return {status:'log_ambiguous'};
 const a=items();return a.length?{status:'restored',turns:a.length,lastRole:role(a[a.length-1])}:{status:'turn_missing'};
 """);}
 static String posted(){return run("""
 if(!thread||!orderOK())return {status:'unknown'};
 const a=items(),e=a.slice().reverse().find(x=>role(x)==='user');
 if(!e)return {status:'empty'};
 const u=userData(e);return u?{status:'posted',marker:u.userId,user:u.user}:{status:'unknown'};
 """);}
 static String read(){return run(RelayScripts.progressFunction()+"""
 if(!editor)return {status:'composer_missing'};
 if(busy()){const a=items(),e=a[a.length-1];return {status:'generating',progressChars:e&&role(e)==='assistant'?progressChars(list(e,'[data-response-markdown]')):0};}
 if(!thread||!orderOK())return {status:'log_ambiguous'};
 const a=items(),n=a.length;
 if(!n)return {status:'turn_missing'};
 const e=a[n-1];if(role(e)!=='assistant'||n<2||role(a[n-2])!=='user')return {status:'no_reply',lastRole:role(e),turns:n};
 const id=holder(e),u=userData(a[n-2]),b=list(e,'[data-response-markdown]');
 if(!id||!u||id.id===u.userId||a.filter(x=>holder(x)?.id===id.id).length!==1||a.filter(x=>holder(x)?.id===u.userId).length!==1)return {status:'response_ambiguous',reason:'message_id_or_prompt',turns:n};
 if(b.length!==1||list(id,'[data-testid="response-footer-actions"]').length!==1)return {status:'response_missing',reason:'body_or_footer',turns:n};
 const text=norm(b[0].innerText);
 return text?{status:'ok',kind:'candidate',id:id.id,text,...u,userSource:'grok_bubble',userCount:1,userParts:1,lastRole:'assistant',turns:n}:{status:'no_reply'};
 """);}
 static String write(String value){return run("const body="+JSONObject.quote(value)+";"+"""
 if(!editor||!home&&!thread)return {status:'composer_missing'};
 if(busy())return {status:'generating'};
 if(norm(editor.value))return {status:'draft_exists'};
 const setter=Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value')?.set;if(!setter)return {status:'unsupported'};
 editor.focus();setter.call(editor,body);editor.dispatchEvent(new Event('input',{bubbles:true}));
 return {status:editor.isConnected&&norm(editor.value)===norm(body)?'filled':'verify_pending'};
 """);}
 static String send(String value,boolean click){return run("const body="+JSONObject.quote(value)+";const click="+click+";"+"""
 if(!editor||!home&&!thread)return {status:'composer_missing'};
 if(busy())return {status:'generating'};
 if(!norm(body)||norm(editor.value)!==norm(body))return {status:'draft_changed'};
 const buttons=list(scope,'button[data-testid="chat-submit"][type="submit"]');
 if(buttons.length>1)return {status:'send_ambiguous'};
 const e=buttons[0];if(!e||e.disabled||e.getAttribute('aria-disabled')==='true')return {status:'send_wait'};
 if(click)e.click();return {status:click?'sent_click':'send_ready',count:1,enabled:1,match:'display'};
 """);}
}
