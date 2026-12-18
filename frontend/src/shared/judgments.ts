// Display categories are not a score. Opinion/value differences are outside the
// five factual/wording judgments and must never be mapped to a warning colour.
export const judgments = {
 unchecked:{label:'확인되지 않음',color:'#8b95a5'},
 uncertain:{label:'확실하지 않음 · 자료 부족',color:'#c9a32b'},
 false:{label:'명백한 거짓',color:'#c35560'},
 overstated:{label:'과도한 단정 · 과장',color:'#d88a37'},
 supported:{label:'사실 일치',color:'#17834a'},
 opinion:{label:'의견·제안',color:'#8954df'},
} as const
export type Judgment = keyof typeof judgments
