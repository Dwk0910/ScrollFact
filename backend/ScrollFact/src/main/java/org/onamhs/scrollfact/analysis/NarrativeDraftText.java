package org.onamhs.scrollfact.analysis;

/** Display-only partial JSON string decoding. This never creates source IDs or validated results. */
final class NarrativeDraftText {
    static String extract(String json) {
        var out=new StringBuilder();String key=null;
        for(int i=0;i<json.length();) {
            char c=json.charAt(i++);
            if(c!='"') {if(c=='{'||c=='['||c==','||c=='}'||c==']')key=null;continue;}
            var value=new StringBuilder();boolean ended=false;
            while(i<json.length()) {
                c=json.charAt(i++);
                if(c=='"'){ended=true;break;}
                if(c=='\\') {
                    if(i>=json.length())break;
                    char escape=json.charAt(i++);
                    if(escape=='u') {
                        if(i+4>json.length())break;
                        try{value.append((char)Integer.parseInt(json.substring(i,i+4),16));i+=4;}catch(NumberFormatException invalid){break;}
                    }else value.append(switch(escape){case 'n'->'\n';case 'r'->'\r';case 't'->'\t';case 'b'->'\b';case 'f'->'\f';default->escape;});
                }else value.append(c);
            }
            int next=i;while(next<json.length()&&Character.isWhitespace(json.charAt(next)))next++;
            if(ended&&next<json.length()&&json.charAt(next)==':'){key=value.toString();i=next+1;continue;}
            if("title".equals(key)||"text".equals(key)) {
                if(!out.isEmpty())out.append("\n\n");
                // A split UTF-16 surrogate must not show a replacement glyph mid-stream.
                if(!value.isEmpty()&&Character.isHighSurrogate(value.charAt(value.length()-1)))value.setLength(value.length()-1);
                out.append(value);
            }
            key=null;
        }
        return out.toString();
    }
}
