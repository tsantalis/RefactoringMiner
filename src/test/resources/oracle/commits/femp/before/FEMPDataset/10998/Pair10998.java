/*
 * Method pair #10998 of the FEMP dataset, https://github.com/YoshikiHigo/FEMPDataset
 * before: method 1072198, indexOfSubArray, selected/743547.java, lines 628-656
 * after: method 1704304, find, selected/1100333.java, lines 27-41
 * The dataset holds only the methods, so both are placed in the same fake class.
 */
public class Pair10998 {

  int indexOfSubArray(byte[] array,byte[] subarray,int startIndex){
    for (int i=startIndex; i < array.length; i++) {
      boolean found=true;
      if (i + subarray.length > array.length) {
        break;
      }
      for (int j=0; j < subarray.length; j++) {
        final byte a=array[i + j];
        final byte b=subarray[j];
        if (a != b) {
          found=false;
          break;
        }
      }
      if (found) {
        return i;
      }
    }
    return -1;
  }
}
