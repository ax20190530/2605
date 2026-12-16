export const factors = {Hz:1,kHz:1000,MHz:1000000}
export function convert(value,from,to){
  return value === '' ? '' : Number((Number(value)*(factors[from]/factors[to])).toPrecision(15))
}
