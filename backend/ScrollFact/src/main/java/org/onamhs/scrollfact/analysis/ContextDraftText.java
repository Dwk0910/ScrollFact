package org.onamhs.scrollfact.analysis;

import java.util.*;

/** Display-only partial JSON decoder. Only public card prose is eligible, never review
 * reasons, relation assessments, original quotes, IDs or provider thoughts. */
final class ContextDraftText {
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
            if(publicCard(stack)&&Set.of("heading","explanation","boundary").contains(frame.key==null?"":frame.key)) {
                if(!value.isEmpty()&&Character.isHighSurrogate(value.charAt(value.length()-1)))value.setLength(value.length()-1);
                if(!value.isEmpty()){if(!out.isEmpty())out.append("\n\n");out.append(value);}
            }
            frame.key=null;
        }
        return out.toString();
    }
    private static boolean publicCard(List<Frame> stack) {
        // Current Groq comparison receipts carry their public prose directly.
        // The other receipt fields (reason, scope, quotes, IDs) stay private.
        if(stack.size()==3) {
            var list=stack.get(1);var row=stack.get(2);
            return list.type=='['&&Set.of("comparisons","cards").contains(list.owner==null?"":list.owner)&&row.type=='{';
        }
        if(stack.size()!=4)return false;
        var list=stack.get(1);var row=stack.get(2);var card=stack.get(3);
        return list.type=='['&&Set.of("decisions","rows").contains(list.owner==null?"":list.owner)
            &&row.type=='{'&&card.type=='{'&&"card".equals(card.owner);
    }
}
