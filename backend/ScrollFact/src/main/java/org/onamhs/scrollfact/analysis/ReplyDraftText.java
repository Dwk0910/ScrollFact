package org.onamhs.scrollfact.analysis;

import java.util.*;

/** Stream the public explanation; edit text is exposed only after patch validation. */
final class ReplyDraftText {
    static void validateProgress(String text) {
        // Stop a doomed generation before it consumes the entire output/deadline budget.
        if(text.length()>240 || java.util.regex.Pattern.compile("(.{20,}?)\\1\\1",java.util.regex.Pattern.DOTALL).matcher(text).find())
            throw new ApiFailure(502,"reply_guard_generation_loop","반복된 AI 응답을 중단하고 검토를 이어갑니다.");
    }
    private static final class Frame {
        final char type; final String owner; String key;
        Frame(char type,String owner){this.type=type;this.owner=owner;}
    }
    static String extract(String json) {
        var stack=new ArrayList<Frame>();var out=new StringBuilder();
        for(int i=0;i<json.length();) {
            char c=json.charAt(i++);
            if(c=='{'||c=='[') {
                String owner=stack.isEmpty()?null:stack.get(stack.size()-1).key;
                stack.add(new Frame(c,owner));continue;
            }
            if(c=='}'||c==']') {if(!stack.isEmpty())stack.remove(stack.size()-1);continue;}
            if(c==',') {if(!stack.isEmpty())stack.get(stack.size()-1).key=null;continue;}
            if(c!='"')continue;
            var value=new StringBuilder();boolean ended=false;
            while(i<json.length()) {
                c=json.charAt(i++);
                if(c=='"'){ended=true;break;}
                if(c=='\\') {
                    if(i>=json.length())break;
                    char escape=json.charAt(i++);
                    if(escape=='u') {
                        if(i+4>json.length())break;
                        try{value.append((char)Integer.parseInt(json.substring(i,i+4),16));i+=4;}
                        catch(NumberFormatException invalid){break;}
                    } else value.append(switch(escape){case 'n'->'\n';case 'r'->'\r';case 't'->'\t';case 'b'->'\b';case 'f'->'\f';default->escape;});
                } else value.append(c);
            }
            if(stack.isEmpty())continue;
            var frame=stack.get(stack.size()-1);
            int next=i;while(next<json.length()&&Character.isWhitespace(json.charAt(next)))next++;
            if(ended&&next<json.length()&&json.charAt(next)==':'){frame.key=value.toString();i=next+1;continue;}
            if(stack.size()==1&&"reason".equals(frame.key)) {
                if(!value.isEmpty()&&Character.isHighSurrogate(value.charAt(value.length()-1)))value.setLength(value.length()-1);
                if(!value.isEmpty()){if(!out.isEmpty())out.append("\n\n");out.append(value);}
            }
            frame.key=null;
        }
        return out.toString();
    }
}
