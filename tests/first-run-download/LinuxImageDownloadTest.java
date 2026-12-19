package pk.falak.linux;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
final class LinuxImageDownloadTest {
    interface Checked{void run()throws Exception;}
    static void rejects(Checked operation)throws Exception{
        try {operation.run();throw new AssertionError("Expected rejection");}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("linux-image-verify");
        File file=dir.resolve("linux.pak").toFile();
        byte[] bytes="verified test fixture".getBytes(StandardCharsets.UTF_8);
        String sha=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        String good="https://kali.download/nethunter-images/kali-2026.3/rootfs/kali-nethunter-rootfs-minimal-arm64.tar.xz";
        if(!good.equals(LinuxImageDownload.endpoint(good).toString()))throw new AssertionError();
        for(String url:new String[]{good.replace("kali.download","example.org"), good+"?a=1",good.replace("arm64","amd64"),"","http://example.org/linux.pak","https://a@b.example/linux.pak","https://example.org/x/../linux.pak","https://example.org/linux.pak?token=1","https://example.org:444/linux.pak"})
            rejects(()->LinuxImageDownload.endpoint(url));
        rejects(()->LinuxImageDownload.store(new ByteArrayInputStream(bytes),bytes.length-1,sha,file,n->{}));
        rejects(()->LinuxImageDownload.store(new ByteArrayInputStream(bytes),bytes.length+1,sha,file,n->{}));
        rejects(()->LinuxImageDownload.store(new ByteArrayInputStream(bytes),bytes.length,"0".repeat(64),file,n->{}));
        try(var files=Files.list(dir)){if(files.count()!=0)throw new AssertionError("Failed downloads left files");}
        LinuxImageDownload.store(new ByteArrayInputStream(bytes),bytes.length,sha,file,n->{});
        if(!java.util.Arrays.equals(bytes,Files.readAllBytes(file.toPath())))throw new AssertionError();
        rejects(()->LinuxImageDownload.store(new ByteArrayInputStream(bytes),bytes.length,sha,file,n->{}));
        Files.delete(file.toPath());Files.delete(dir);
        System.out.println("14 checks passed: HTTPS URL rules, truncation, excess bytes, digest, cleanup, verified install and no overwrite.");
    }
}
