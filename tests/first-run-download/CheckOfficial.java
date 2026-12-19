package pk.falak.linux;
import java.io.File;
public class CheckOfficial {
    public static void main(String[] a) throws Exception {
        int count=OfficialRootfs.convert(new File(a[0]),new File(a[1]),a[2]);
        int expected=a[2].equals("armhf")?32580:34308;
        if(count!=expected)throw new AssertionError(count+" != "+expected);
        System.out.println(a[2]+" converted: "+count+" records");
    }
}
