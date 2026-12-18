package org.onamhs.scrollfact.analysis;
import java.util.regex.Pattern;

/** Conservative Korean stance-form check, not a claim of complete semantic verification. */
final class ReplyStanceGuard {
    private static final Pattern ADVOCACY=Pattern.compile("(?:면|어도|아도|해도)\\s*(?:되잖|된다|돼|되는|좋겠|좋아)|(?:해야\\s*(?:해|지|한다)|하는\\s*게\\s*맞)");
    private static final Pattern DOUBT=Pattern.compile("(?:면|어도|아도|해도)\\s*(?:되겠|괜찮겠|맞겠)[^.!?]{0,10}\\?|(?:안\\s*(?:돼|된다|되는)|하면\\s*안|하지\\s*말)");
    private static final Pattern OWN_FOR=Pattern.compile("(?:난|나는|저는|전)\\s*[^.!?]{0,100}찬성");
    private static final Pattern OWN_AGAINST=Pattern.compile("(?:난|나는|저는|전)\\s*[^.!?]{0,100}반대");
    private static final Pattern DEMAND=Pattern.compile("[가-힣]{1,20}면\\s*안\\s*(?:되나|돼|됩니까|되는(?:거임|건가|거야|것)?|될까|되냐)[?？]?");
    static boolean dropsDemand(String original,String revised) {
        var demand=DEMAND.matcher(original);
        while(demand.find())if(!revised.contains(demand.group()))return true;
        return false;
    }
    static boolean reverses(String original,String replacement) {
        return ADVOCACY.matcher(original).find()&&!DOUBT.matcher(original).find()&&DOUBT.matcher(replacement).find()
            ||OWN_FOR.matcher(original).find()&&!OWN_AGAINST.matcher(original).find()
                &&OWN_AGAINST.matcher(replacement).find()&&!OWN_FOR.matcher(replacement).find()
            ||OWN_AGAINST.matcher(original).find()&&!OWN_FOR.matcher(original).find()
                &&OWN_FOR.matcher(replacement).find()&&!OWN_AGAINST.matcher(replacement).find();
    }
}
