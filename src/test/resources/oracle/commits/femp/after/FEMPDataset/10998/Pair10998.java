/*
 * Method pair #10998 of the FEMP dataset, https://github.com/YoshikiHigo/FEMPDataset
 * before: method 1072198, indexOfSubArray, selected/743547.java, lines 628-656
 * after: method 1704304, find, selected/1100333.java, lines 27-41
 * The dataset holds only the methods, so both are placed in the same fake class.
 */
public class Pair10998 {

  int find(byte[] buffer,byte[] searchbuffer,int startpos){
    int retval=-1;
    for (int i=startpos; i < buffer.length - searchbuffer.length + 1; i++) {
      boolean found=true;
      for (int l=0; l < searchbuffer.length; l++) {
        if (buffer[i + l] != searchbuffer[l]) {
          found=false;
        }
      }
      if (found) {
        return i;
      }
    }
    return retval;
  }
}
