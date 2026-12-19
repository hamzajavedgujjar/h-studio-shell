package pk.falak.linux;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.speech.RecognizerIntent;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;
import static pk.falak.linux.Frost.*;

/** Native English chat. Requests go only to the existing audited support server.
 * No API key, automatic shell execution, WebView bridge, or background data upload. */
final class KaliAgent {
    static final String ENDPOINT=ReleaseNetworkSafety.ORIGIN+"/api/chat";
    static final int PICK=670,VOICE=671;
    static final int MAX_IMAGE=1050000;
    static final class Message {
        final String role,text;
        final boolean error;
        Message(String role,String text,boolean error){this.role=role;this.text=text;this.error=error;}
    }
    final Main a;
    final ArrayList<Message> history=new ArrayList<>(),display=new ArrayList<>();
    String session=UUID.randomUUID().toString(),attachment=null,draft="";
    boolean busy,loadingImage;long sendAt;
    LinearLayout messages;
    ScrollView scroll;
    EditText input;
    TextView status,attachmentView,sendButton,pickButton,voiceButton;
    KaliAgent(Main a){this.a=a;}
    void detach(){
        if(input!=null)draft=input.getText().toString();
        messages=null;scroll=null;input=null;status=null;attachmentView=null;sendButton=null;pickButton=null;voiceButton=null;
    }
    View show(){return show(false);}
    View show(boolean compact){
        LinearLayout body=a.col();body.setPadding(a.dp(compact?4:12),a.dp(compact?4:10),a.dp(compact?4:12),a.dp(compact?4:10));
        LinearLayout header=a.card(compact?7:13,compact?5:12,true),head=a.row();
        a.add(head,a.dragon(14),compact?26:42,compact?26:42,0,0,0);
        LinearLayout title=a.col();a.add(title,a.txt("Kali AI Agent",compact?14:19,SNOW,true));
        status=a.txt("Online assistance",12,SILVER,false);a.add(title,status,WRAP,4);a.grow(head,title,WRAP,10);
        TextView fresh=a.button("New",12,ICE,TINT,HAIR,v->{if(!busy&&!loadingImage){history.clear();display.clear();session=UUID.randomUUID().toString();draft="";attachment=null;if(input!=null)input.setText("");render();}});a.add(head,fresh,compact?40:52,compact?30:42,4,0,0);
        a.add(header,head);if(!compact)a.add(header,a.txt("Linux setup, shell errors and safe troubleshooting",12,SILVER,false),WRAP,9);
        a.add(body,header);
        messages=a.col();messages.setPadding(0,a.dp(8),0,a.dp(8));scroll=a.scrolling(messages);a.fill(body,scroll,4);
        attachmentView=a.button("",12,ICE,TINT,HAIR,v->{if(!busy&&!loadingImage){attachment=null;renderState();}});a.add(body,attachmentView,38,5);
        LinearLayout composer=a.row();a.box(composer,6,5);composer.setBackground(a.glass(24,false));
        pickButton=a.button("+",22,ICE,TINT,HAIR,v->pick());pickButton.setContentDescription("Attach screenshot");a.add(composer,pickButton,40,44,0,0,0);
        input=a.editorField();input.setTextColor(a.uiText(SNOW));input.setHintTextColor(a.uiText(MUTED));input.setTextSize(15);input.setHint("Ask Kali AI…");input.setBackgroundColor(0);input.setPadding(a.dp(7),a.dp(3),a.dp(7),a.dp(3));
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|InputType.TYPE_TEXT_FLAG_MULTI_LINE);input.setMaxLines(3);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(800)});input.setImeOptions(EditorInfo.IME_ACTION_SEND);input.setText(draft);
        input.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEND){submit();return true;}return false;});a.grow(composer,input,WRAP,3);
        voiceButton=a.button("Mic",11,ICE,TINT,HAIR,v->voice());voiceButton.setContentDescription("Dictate message");a.add(composer,voiceButton,43,44,3,0,0);
        sendButton=a.button("↑",24,INK,ICE,0,v->submit());sendButton.setContentDescription("Send message");a.add(composer,sendButton,43,44,4,0,0);
        a.add(body,composer,WRAP,5);
        TextView notice=a.txt("Network required · AI can make mistakes. Never share passwords or private keys.",11,MUTED,false);notice.setGravity(Gravity.CENTER);if(!compact)a.add(body,notice,WRAP,7);else a.add(body,a.txt("AI may err · do not send secrets",9,MUTED,false),WRAP,2);
        render();return body;
    }
    void renderState(){
        if(status==null)return;
        status.setText(busy?"Generating live response…":loadingImage?"Preparing screenshot…":"Online assistance");
        status.setTextColor(a.uiText(busy?ICE:SILVER));
        boolean enabled=!busy&&!loadingImage;
        sendButton.setEnabled(enabled);pickButton.setEnabled(enabled);voiceButton.setEnabled(enabled);
        input.setEnabled(enabled);
        attachmentView.setVisibility(attachment!=null||loadingImage?View.VISIBLE:View.GONE);
        attachmentView.setText(loadingImage?"Preparing screenshot…":"Screenshot attached · Tap to remove");
    }
    void render(){
        if(messages==null||scroll==null)return;
        messages.removeAllViews();
        if(display.isEmpty()){
            LinearLayout welcome=a.card(17,17,false);a.add(welcome,a.txt("How can I help?",24,SNOW,true));
            a.add(welcome,a.txt("Ask about your Kali installation, basic commands, terminal messages or app features. Responses are generated live.",14,SILVER,false),WRAP,9);
            for(String prompt:new String[]{"How do I start the Linux terminal?","How can I check installed packages?","What does a permission error mean?"}){
                TextView chip=a.button(prompt,12,ICE,TINT,HAIR,v->{if(input!=null){input.setText(prompt);input.setSelection(prompt.length());}});a.add(welcome,chip,46,8);
            }a.add(messages,welcome,WRAP,5);
        }
        for(Message m:display){
            boolean own="user".equals(m.role);
            LinearLayout row=a.row();row.setGravity(own?Gravity.END:Gravity.START);
            LinearLayout bubble=a.card(13,12,false);bubble.setBackground(a.bg(own?0xb32f6275:m.error?0xc442263c:0xd0213549,18,own?0x7090e9f3:HAIR));
            int width=Math.max(140,Math.min(a.width()-52,Math.round(a.width()*.84f)));
            a.add(bubble,a.cap(own?"YOU":m.error?"NOTICE":"KALI AI",own?ICE:m.error?ROSE:SILVER));
            TextView value=a.txt(m.text,15,SNOW,false);value.setTextIsSelectable(true);value.setLineSpacing(a.dp(3),1);a.add(bubble,value,WRAP,5);
            a.add(row,bubble,width,WRAP,0,0,0);a.add(messages,row,WRAP,7);
        }
        if(busy){TextView pending=a.txt("Kali AI is thinking…",13,ICE,false);a.add(messages,pending,WRAP,10);}
        renderState();scroll.post(()->{if(scroll!=null)scroll.fullScroll(View.FOCUS_DOWN);});
    }
    void submit(){
        if(input==null||busy||loadingImage)return;
        if(android.os.SystemClock.elapsedRealtime()<sendAt){a.note("AI service is busy. Please wait before retrying.");return;}
        String question=input.getText().toString().trim();
        if(question.isEmpty()&&attachment==null)return;
        if(question.isEmpty())question="Please explain this screenshot and suggest safe troubleshooting steps.";
        final String text=question,image=attachment,requestSession=session;
        final ArrayList<Message> context=new ArrayList<>(history);
        context.add(new Message("user",text,false));
        display.add(new Message("user",text+(image!=null?"\n[Screenshot attached]":""),false));
        input.setText("");draft="";attachment=null;busy=true;render();
        new Thread(()->{
            long retry=0;
            try{
                JSONObject payload=new JSONObject();payload.put("site","kali");payload.put("language","en");payload.put("session",requestSession);
                JSONArray values=new JSONArray();
                for(int i=Math.max(0,context.size()-10);i<context.size();i++){
                    Message m=context.get(i);JSONObject item=new JSONObject();item.put("role",m.role);item.put("content",m.text.substring(0,Math.min(1600,m.text.length())));values.put(item);
                }
                payload.put("messages",values);
                if(image!=null)payload.put("image",image);
                HttpURLConnection conn=(HttpURLConnection)new URL(ENDPOINT).openConnection();
                conn.setInstanceFollowRedirects(false);conn.setRequestMethod("POST");conn.setConnectTimeout(15000);conn.setReadTimeout(60000);conn.setDoOutput(true);conn.setRequestProperty("Content-Type","application/json; charset=utf-8");conn.setUseCaches(false);conn.setRequestProperty("Cache-Control","no-store");
                byte[] bytes=payload.toString().getBytes(StandardCharsets.UTF_8);conn.setFixedLengthStreamingMode(bytes.length);
                try{
                    try(OutputStream out=conn.getOutputStream()){out.write(bytes);}
                    int code=conn.getResponseCode();retry=ReleaseNetworkSafety.retryDelayMillis(code,conn.getHeaderField("Retry-After"));if(retry>0)throw new IOException("AI service is busy. Please wait before retrying.");InputStream response=code>=200&&code<300?conn.getInputStream():conn.getErrorStream();
                    String raw=read(response);
                    JSONObject result=new JSONObject(raw);
                    if(code<200||code>=300)throw new IOException(result.optString("error","AI service is temporarily unavailable."));
                    String reply=result.optString("reply","").trim();
                    if(reply.isEmpty())throw new IOException("The live agent returned no response.");
                    String ticket=result.optString("ticket","");
                    a.h.post(()->{if(a.isDestroyed()||!session.equals(requestSession))return;history.add(new Message("user",text,false));history.add(new Message("assistant",reply,false));if(history.size()>20)history.subList(0,history.size()-20).clear();display.add(new Message("assistant",reply,false));if(!ticket.isEmpty()&&!"null".equals(ticket))display.add(new Message("assistant","Support ticket: "+ticket+" · Pending review",false));busy=false;render();});
                }finally{conn.disconnect();}
            }catch(Exception error){
                final long wait=retry;String msg=error instanceof IOException&&error.getMessage()!=null?error.getMessage():"Could not reach the AI service. Check your connection and try again.";
                a.h.post(()->{if(a.isDestroyed()||!session.equals(requestSession))return;if(wait>0)sendAt=android.os.SystemClock.elapsedRealtime()+wait;display.add(new Message("assistant",msg,true));busy=false;render();});
            }
        },"kali-agent-chat").start();
    }
    static String read(InputStream stream)throws IOException{
        if(stream==null)throw new IOException("AI server returned no response.");
        return ReleaseNetworkSafety.readUtf8(stream,131072,60000);
    }
    void pick(){
        if(busy||loadingImage)return;Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.setType("image/*");intent.addCategory(Intent.CATEGORY_OPENABLE);
        try{a.startActivityForResult(intent,PICK);}catch(Exception e){a.note("No image picker is available.");}
    }
    void voice(){
        if(busy||loadingImage)return;
        Intent speech=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE,Locale.ENGLISH.toLanguageTag());speech.putExtra(RecognizerIntent.EXTRA_PROMPT,"Speak your question");
        try{a.startActivityForResult(speech,VOICE);}catch(Exception e){a.note("Speech recognition is unavailable on this device.");}
    }
    void result(int request,int result,Intent data){
        if(result!=Activity.RESULT_OK||data==null)return;
        if(request==VOICE){
            ArrayList<String> text=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if(text!=null&&!text.isEmpty()){draft=text.get(0);if(input!=null){input.setText(draft);input.setSelection(input.length());}}
        }else if(request==PICK&&data.getData()!=null){
            final Uri uri=data.getData();loadingImage=true;renderState();
            new Thread(()->{
                String encoded=null;try{
                    BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                    try(InputStream in=a.getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,bounds);}
                    if(bounds.outWidth<1||bounds.outHeight<1)throw new IOException("Invalid image");
                    BitmapFactory.Options options=new BitmapFactory.Options();int sample=1;while(Math.max(bounds.outWidth,bounds.outHeight)/sample>1280)sample*=2;options.inSampleSize=sample;
                    Bitmap bitmap;try(InputStream in=a.getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(in,null,options);}
                    if(bitmap==null)throw new IOException("Invalid image");
                    ByteArrayOutputStream out=new ByteArrayOutputStream();
                    for(int quality=85;quality>=40;quality-=15){out.reset();bitmap.compress(Bitmap.CompressFormat.JPEG,quality,out);if(out.size()<MAX_IMAGE)break;}
                    bitmap.recycle();if(out.size()>MAX_IMAGE)throw new IOException("Image too large");
                    encoded="data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
                }catch(Exception ignored){}
                final String img=encoded;
                a.h.post(()->{if(a.isDestroyed())return;loadingImage=false;attachment=img;if(img==null)a.note("Could not attach image. Try a smaller screenshot.");renderState();});
            },"kali-agent-image").start();
        }
    }
}
