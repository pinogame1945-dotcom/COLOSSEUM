package com.colosseum.arena;
import org.json.JSONObject;

/** Claude adapter: selectors from the four user-captured UI snapshots. */
final class ClaudeScripts {
 private static String run(String body){return """
 (()=>{if(location.protocol!=='https:'||location.hostname!=='claude.ai'||location.port&&location.port!=='443')return {status:'origin'};
 const visible=e=>e&&e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
 const list=(r,s)=>Array.from(r.querySelectorAll(s)).filter(visible);
 const norm=s=>String(s||'').replace(/\\r\\n/g,'\\n').trim();
 const editorNorm=s=>norm(s).replace(/\\u00a0/g,' ');
 const usable=e=>visible(e)&&!e.disabled&&!e.readOnly&&e.getAttribute('aria-disabled')!=='true';
 const editors=list(document,'[data-testid="chat-input"][contenteditable="true"]').filter(usable);
 const editor=editors.length===1?editors[0]:null;
 const scope=editor?.closest('[data-composer-card-holder]')||null;
 const home=location.pathname==='/new'&&!location.search&&!location.hash;
 const thread=/^\\/chat\\/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\\/?$/.test(location.pathname);
 const logs=list(document,'[data-testid="transcript-list"]');
 const log=logs.length===1?logs[0]:null;
 const rows=()=>log?list(log,'[data-testid="transcript-row"]'):[];
 const lastRow=()=>{const a=rows(),tail=a.filter(e=>e.hasAttribute('data-last-message'));return tail.length===1&&tail[0]===a[a.length-1]?tail[0]:null;};
 const role=e=>{const u=list(e,'[data-testid="user-message"]'),a=list(e,'[data-testid="assistant-message"]');return u.length===1&&!a.length?'user':a.length===1&&!u.length?'assistant':'other';};
 const message=(row,r)=>{const a=list(row,'[data-testid="'+r+'-message"]');return a.length===1?a[0]:null;};
 const messageId=(e,r)=>{
  if(!e)return '';
  const id=e.getAttribute('id')||'';
  if(id&&!/^(_r_|base-ui-)/.test(id))return id;
  const key=e.getAttribute('data-turn-key')||e.closest('[data-turn-key]')?.getAttribute('data-turn-key')||'';
  return key?r+':'+key:'';
 };
 // Claude renders the actual user text inside p.whitespace-pre-wrap.break-words.
 // Keep separate representations: never infer equality from length or similarity.
 const userData=e=>{
  const u=message(e,'user'),id=messageId(u,'user');
  if(!u||!id)return null;
  const display=norm(u.innerText);
  const found=list(u,'p.whitespace-pre-wrap.break-words');
  const parts=found.filter(x=>!found.some(y=>y!==x&&y.contains(x)));
  const raw=parts.length?norm(parts.map(x=>x.textContent||'').join('\\n')):'';
  const rendered=parts.length?norm(parts.map(x=>x.innerText||'').join('\\n')):'';
  // A hard break has no textContent of its own; preserve it in a separate candidate.
  const plain=n=>{
   if(n.nodeType===3)return n.nodeValue||'';
   if(n.nodeType!==1)return '';
   if(n.tagName==='BR')return '\\n';
   if(!['P','SPAN','B','STRONG','I','EM','U','S','CODE','A'].includes(n.tagName))return null;
   const a=Array.from(n.childNodes||[]).map(plain);
   return a.some(x=>x===null)?null:a.join('');
  };
  const tree=parts.map(plain),struct=parts.length&&tree.every(x=>x!==null)?norm(tree.join('\\n')):'';
  const text=raw||struct||rendered||display;
  return text?{user:text,userId:id,userRaw:raw,userParagraph:rendered,userStructural:struct,userDisplay:display,userSource:raw?'claude_paragraph_raw':'claude_user_message',userCount:1,userParts:parts.length}:null;
 };
 const busy=()=>!!(scope&&list(scope,'[data-busy],[data-stop-arm]').length||log&&list(log,'[data-testid="assistant-message"][data-busy],[data-testid="assistant-message"][data-is-streaming="true"]').length);
 const orderOK=()=>log&&getComputedStyle(log).flexDirection!=='column-reverse';
 const paragraphText=el=>{
  const nodes=Array.from(el.childNodes||[]);
  if(!nodes.length||!nodes.every(n=>n.nodeType===1&&['P','DIV'].includes(n.tagName)))return null;
  const inline=n=>{
   if(n.nodeType===3)return n.nodeValue||'';
   if(n.nodeType!==1)return null;
   if(n.tagName==='BR')return n.classList?.contains('ProseMirror-trailingBreak')?'':'\\n';
   if(!['P','DIV','SPAN','B','STRONG','I','EM','U','S','CODE','A'].includes(n.tagName))return null;
   if(['P','DIV'].includes(n.tagName)&&!nodes.includes(n))return null;
   const parts=Array.from(n.childNodes||[]).map(inline);return parts.some(x=>x===null)?null:parts.join('');
  };
  const parts=nodes.map(inline);return parts.some(x=>x===null)?null:parts.join('\\n');
 };
 const draftMatch=body=>{const expected=editorNorm(body),raw=editorNorm(editor?.innerText),struct=editor?paragraphText(editor):null;
  return !!expected&&(raw===expected||struct!==null&&editorNorm(struct)===expected);
 };
 """+RelayScripts.progressFunction()+"""
 const generationStatus=()=>{
  const tail=lastRow(),answer=tail&&role(tail)==='assistant'?message(tail,'assistant'):null;
  return {status:'generating',progressChars:answer?progressChars(list(answer,'[data-perf-reply-text]')):0};
 };
 """+body+"})()";}
 static String blank(){return run("""
 if(document.readyState!=='complete'||!editor||!scope)return {status:'not_ready',reason:'composer_missing'};
 if(!home||busy())return {status:'not_blank',reason:'not_new_route'};
 if(norm(editor.innerText))return {status:'not_blank',reason:'draft_exists'};
 const turns=document.querySelectorAll('[data-testid="transcript-row"],[data-testid="user-message"],[data-testid="assistant-message"]').length;
 return turns?{status:'not_blank',reason:'existing_messages',turns}:{status:'blank',turns:0,editors:1};
 """);}
 static String restore(){return run("""
 if(document.readyState!=='complete'||!editor||!scope||!thread)return {status:'document_loading'};
 if(!orderOK())return {status:'log_ambiguous'};
 const a=rows(),tail=lastRow();return tail&&role(tail)!=='other'?{status:'restored',turns:a.length,lastRole:role(tail)}:{status:'turn_missing'};
 """);}
 static String posted(){return run("""
 if(!thread||!orderOK())return {status:'unknown'};
 const a=rows(),tail=lastRow();if(!tail)return {status:'unknown'};
 const e=a.slice().reverse().find(x=>role(x)==='user');
 if(!e)return {status:'empty'};
 const u=userData(e);return u?{status:'posted',marker:u.userId,...u}:{status:'unknown'};
 """);}
 static String destination(){return run("""
 if(!editor||!scope)return {status:'composer_missing'};
 if(busy())return generationStatus();
 if(!thread||!orderOK())return {status:'log_ambiguous'};
 const a=rows(),tail=lastRow();if(!tail)return {status:'turn_missing'};
 const e=a.slice().reverse().find(x=>role(x)==='user');
 const id=e?messageId(message(e,'user'),'user'):'';
 return id?{status:'ready',marker:id}:{status:'post_marker_missing'};
 """);}
 static String read(){return run("""
 if(!editor||!scope)return {status:'composer_missing'};
 if(busy())return generationStatus();
 if(!thread||!orderOK())return {status:'log_ambiguous'};
 const a=rows(),n=a.length,e=lastRow();
 if(!e)return {status:'turn_missing'};
 if(role(e)!=='assistant'||n<2||role(a[n-2])!=='user')return {status:'no_reply',lastRole:role(e),turns:n};
 const answer=message(e,'assistant'),id=messageId(answer,'assistant'),u=userData(a[n-2]);
 if(!id||!u||id===u.userId)return {status:'response_ambiguous',reason:'message_id_or_prompt',turns:n};
 if(answer.hasAttribute('data-busy')||answer.getAttribute('data-is-streaming')==='true')return generationStatus();
 const roots=list(answer,'[data-perf-reply-text]');
 const b=roots.filter(x=>!roots.some(y=>y!==x&&y.contains(x)));
 if(!b.length||list(answer,'[data-testid="message-actions"]').length!==1)return {status:'response_missing',reason:'body_or_footer',turns:n};
 const text=b.map(x=>norm(x.innerText)).filter(Boolean).join('\\n\\n');
 return text?{status:'ok',kind:'candidate',id,text,...u,lastRole:'assistant',turns:n}:{status:'no_reply'};
 """);}
 static String write(String value){return run("const body="+JSONObject.quote(value)+";"+"""
 if(!editor||!scope||!home&&!thread)return {status:'composer_missing'};
 if(busy())return {status:'generating'};
 if(draftMatch(body))return {status:'filled',match:'existing'};
 if(norm(editor.innerText))return {status:'draft_exists'};
 editor.focus();
 const range=document.createRange();range.selectNodeContents(editor);range.collapse(false);
 const sel=window.getSelection();sel.removeAllRanges();sel.addRange(range);
 document.execCommand('insertText',false,body);
 return {status:editor.isConnected&&draftMatch(body)?'filled':'verify_pending'};
 """);}
 static String send(String value,boolean click){return run("const body="+JSONObject.quote(value)+";const click="+click+";"+"""
 if(!editor||!scope||!home&&!thread)return {status:'composer_missing'};
 if(busy())return {status:'generating'};
 if(!draftMatch(body))return {status:'draft_changed'};
 const buttons=list(scope,'button[data-testid="chat-input-send"]');
 if(buttons.length>1)return {status:'send_ambiguous'};
 const e=buttons[0];if(!usable(e))return {status:'send_wait'};
 if(click)e.click();return {status:click?'sent_click':'send_ready',count:1,enabled:1,match:'display'};
 """);}
}
