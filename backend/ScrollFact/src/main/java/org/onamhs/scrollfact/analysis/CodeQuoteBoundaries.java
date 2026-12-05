package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.util.regex.Pattern;

/** Protect literal Markdown code spans from sentence splitting; never rewrites source text. */
final class CodeQuoteBoundaries {
    private static final Pattern FENCE=Pattern.compile("(?m)^ {0,3}(`{3,}|~{3,})([^\\r\\n]*)(?:\\r\\n|\\n|\\r|$)");
    private static final Pattern TICKS=Pattern.compile("`+");
    private record Span(int start,int end) {}
    record Boundaries(BitSet interiors,Set<Integer> blockEdges) {}

    static Boundaries analyze(String text) {
        var protectedEnds=new BitSet(text.length()+1);
        var fencedChars=new BitSet(text.length());
        var blockEdges=new TreeSet<Integer>();
        var fences=FENCE.matcher(text);
        int start=-1,width=0; char delimiter=0;
        while(fences.find()) {
            String marker=fences.group(1),tail=fences.group(2);
            if(start<0) {
                if(marker.charAt(0)=='`'&&tail.indexOf('`')>=0) continue;
                start=fences.start();width=marker.length();delimiter=marker.charAt(0);
            } else if(marker.charAt(0)==delimiter&&marker.length()>=width&&tail.isBlank()) {
                protect(protectedEnds,start,fences.end());fencedChars.set(start,fences.end());
                if(start>0)blockEdges.add(start);blockEdges.add(fences.end());start=-1;
            }
        }
        if(start>=0) {
            protect(protectedEnds,start,text.length());fencedChars.set(start,text.length());
            if(start>0)blockEdges.add(start);blockEdges.add(text.length());
        }

        var tokens=new ArrayList<Span>(); var ticks=TICKS.matcher(text);
        while(ticks.find()) {
            if(fencedChars.get(ticks.start())) continue;
            int slash=0;for(int p=ticks.start()-1;p>=0&&text.charAt(p)=='\\';p--)slash++;
            if(slash%2==0) tokens.add(new Span(ticks.start(),ticks.end()));
        }
        // Pre-index matching delimiter lengths to avoid repeatedly scanning unmatched runs.
        var next=new int[tokens.size()];Arrays.fill(next,-1);var latest=new HashMap<Integer,Integer>();
        for(int i=tokens.size()-1;i>=0;i--) {
            var token=tokens.get(i);int length=token.end()-token.start();
            next[i]=latest.getOrDefault(length,-1);latest.put(length,i);
        }
        for(int i=0;i<tokens.size();i++) {
            int close=next[i];if(close<0)continue;
            // Inline code cannot span a fenced block.
            int fence=fencedChars.nextSetBit(tokens.get(i).end());
            if(fence>=0&&fence<tokens.get(close).start())continue;
            protect(protectedEnds,tokens.get(i).start(),tokens.get(close).end());i=close;
        }
        return new Boundaries(protectedEnds,Collections.unmodifiableSet(blockEdges));
    }
    private static void protect(BitSet offsets,int start,int end) {
        if(end>start+1) offsets.set(start+1,end);
    }
}
