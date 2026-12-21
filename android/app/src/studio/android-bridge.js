
// Bundled only in the APK; website stays unchanged.
(function(){
 if(!window.MarkaniNative)return;
 const N=window.MarkaniNative,role=N.role();
 const fail=e=>String(e?.message||e);
 async function writeNative(blob,name){
   if(!(blob instanceof Blob)||!blob.size)throw Error('빈 파일');
   let error=N.beginFile(name,blob.type||'application/octet-stream',blob.size);
   if(error)throw Error(error);
   try{
     for(let i=0;i<blob.size;i+=196608){
       let bytes=new Uint8Array(await blob.slice(i,i+196608).arrayBuffer()),s='';
       for(let j=0;j<bytes.length;j+=8192)s+=String.fromCharCode(...bytes.subarray(j,j+8192));
       error=N.writeFile(btoa(s));if(error)throw Error(error);
     }
     error=N.finishFile();if(error)throw Error(error);
   }catch(e){N.abortFile();throw e}
 }
 if(role==='editor'){
   let saveQueue=Promise.resolve();
   download=function(blob,name){saveQueue=saveQueue.catch(()=>{}).then(()=>writeNative(blob,name)).then(()=>msg('파일 저장 완료')).catch(e=>msg('파일 저장 실패: '+fail(e)))};
   const settings=showSettings28;
   showSettings28=function(){
     settings();
     const action=button('백그라운드 영상 출력 시작',()=>{
       try{
         if(playing||recording||hasDraft13())throw Error('재생을 중지하고 자세를 저장하세요');
         const data=JSON.stringify({project:snapshot(),options:{size:export28.size,fps:export28.fps,aspect:export28.aspect,scope:export28.scope,audio:export28.audio,quality:export28.quality,format:export28.format}});
         const error=N.start(data);if(error)throw Error(error);
         dialog28.close();msg('백그라운드 출력 요청됨 · 알림창에서 확인');
       }catch(e){msg(fail(e))}
     },'primary');
     const row=document.createElement('div');row.className='expSummary';
     const info=document.createElement('div');info.textContent='안드로이드 백그라운드 출력 (시험판) · MP4 우선, 미지원 시 WebM/MKV · 다운로드/Markani에 저장';
     row.append(info,action,button('출력 상태',()=>msg(N.status())),button('백그라운드 출력 취소',()=>N.cancel()));
     dialog28.insertBefore(row,dialog28.lastElementChild);
   };
   return;
 }
 if(role!=='renderer')return;
 let done=false;
 const failed=e=>{if(!done){done=true;N.failure(fail(e))}};
 const realFail=fail28;
 fail28=function(j,message){realFail(j,message);failed(message)};
 const progressBase=updateProgress28;
 updateProgress28=function(j,elapsed){progressBase(j,elapsed);let p=Math.min(99,Math.floor(elapsed/j.total*100));N.progress(p,'영상 렌더링 '+p+'% · '+j.frames+' 프레임')};
 const restoreBase=restore28;
 restore28=function(j){restoreBase(j);if(j.cancelled)return;queueMicrotask(async()=>{if(done)return;if(!result28?.blob)return failed('영상 결과가 없습니다');try{N.progress(99,'파일 저장 중');await writeNative(result28.blob,result28.name);if(wav29?.blob)await writeNative(wav29.blob,'markani_audio.wav');done=true;N.complete(result28.name)}catch(e){failed(e)}})};
 out633Auto=false;
 async function bootNative(){
   for(let i=0;i<600&&!window.markaniBootFix?.ready;i++)await new Promise(r=>setTimeout(r,100));
   if(!window.markaniBootFix?.ready)throw Error('제작소 초기화 실패');
   const data=JSON.parse(N.getJob());if(!data.project||!data.options)throw Error('프로젝트 형식 오류');
   closeHome30();autosave=false;applyRecovery20(data.project);Object.assign(export28,data.options);
   exact29=true;out633Auto=false;unified36=!!export28.audio;
   N.progress(0,'영상 프레임 준비 중');
   if(!dialog28.open)dialog28.showModal();
   if(export28.format!=='webm'&&mp46available()&&(!export28.audio||typeof AudioEncoder==='function'&&typeof AudioData==='function'))await exactMP46();
   else await exactStart29();
   if(!done&&!job28&&!result28?.blob)failed('렌더링 결과 없음');
 }
 bootNative().catch(failed);
})();
