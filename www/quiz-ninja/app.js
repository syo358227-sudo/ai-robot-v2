const $=id=>document.getElementById(id);
const keys=['qn_mobile_provider','qn_mobile_key'];
function load(){ $('provider').value=localStorage.getItem(keys[0])||'openrouter'; $('apikey').value=localStorage.getItem(keys[1])||''; }
$('save').addEventListener('click',()=>{localStorage.setItem(keys[0],$('provider').value);localStorage.setItem(keys[1],$('apikey').value.trim());$('status').textContent='Pengaturan disimpan di perangkat ini.';});
$('clear').addEventListener('click',()=>{$('question').value='';$('options').value='';$('answer').style.display='none';$('answer').textContent='';$('status').textContent='';});
$('ask').addEventListener('click',async()=>{
 const q=$('question').value.trim(), key=$('apikey').value.trim(), provider=$('provider').value;
 if(!q){$('status').textContent='Masukkan soal latihan terlebih dahulu.';return;}
 if(!key){$('status').textContent='Masukkan API key terlebih dahulu.';return;}
 const opts=$('options').value.split('\n').map(x=>x.trim()).filter(Boolean);
 const prompt=`Kamu adalah tutor belajar. Bahas soal latihan berikut dalam bahasa Indonesia. Berikan jawaban paling tepat jika informasinya cukup, alasan/langkah berpikir, dan konsep yang perlu dipahami. Jika ambigu atau informasi kurang, katakan jujur dan jangan menebak. Jangan mengendalikan situs atau mengirim jawaban ke platform ujian.\n\nSoal: ${q}${opts.length?'\n\nPilihan:\n'+opts.join('\n'):''}`;
 $('ask').disabled=true;$('status').textContent='Sedang meminta pembahasan dari AI...';$('answer').style.display='none';
 try{
   let answer='';
   if(provider==='openrouter'){
    const r=await fetch('https://openrouter.ai/api/v1/chat/completions',{method:'POST',headers:{'Authorization':'Bearer '+key,'Content-Type':'application/json','X-Title':'Quiz Ninja Mobile'},body:JSON.stringify({model:'google/gemini-2.0-flash-exp:free',messages:[{role:'user',content:prompt}],max_tokens:900,temperature:.2})});
    const d=await r.json();if(!r.ok)throw Error(d.error?.message||'OpenRouter error '+r.status);answer=d.choices?.[0]?.message?.content||'Tidak ada jawaban.';
   }else if(provider==='gemini'){
    const r=await fetch('https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key='+encodeURIComponent(key),{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({contents:[{parts:[{text:prompt}]}],generationConfig:{maxOutputTokens:900,temperature:.2}})});
    const d=await r.json();if(!r.ok)throw Error(d.error?.message||'Gemini error '+r.status);answer=d.candidates?.[0]?.content?.parts?.map(p=>p.text||'').join('\n')||'Tidak ada jawaban.';
   }else{
    const r=await fetch('https://api.groq.com/openai/v1/chat/completions',{method:'POST',headers:{'Authorization':'Bearer '+key,'Content-Type':'application/json'},body:JSON.stringify({model:'llama-3.3-70b-versatile',messages:[{role:'user',content:prompt}],max_tokens:900,temperature:.2})});
    const d=await r.json();if(!r.ok)throw Error(d.error?.message||'Groq error '+r.status);answer=d.choices?.[0]?.message?.content||'Tidak ada jawaban.';
   }
   $('answer').textContent=answer;$('answer').style.display='block';$('status').textContent='Pembahasan selesai.';
 }catch(e){$('status').textContent='Gagal: '+e.message;}
 finally{$('ask').disabled=false;}
});
if('serviceWorker' in navigator && location.protocol.startsWith('http')) navigator.serviceWorker.register('./sw.js').catch(()=>{});
load();