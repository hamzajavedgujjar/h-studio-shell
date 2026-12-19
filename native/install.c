// Falak Linux. The signed APK contains a normalized stream of regular files,
// directories, hard links and finally symbolic links. No paths are user-supplied.
#include <fcntl.h>
#include <unistd.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <errno.h>
#include <zlib.h>
#ifdef __ANDROID__
#include <jni.h>
#endif
static int progress;
static int safe(const char *p) {
    if(!*p||*p=='/')return 0;
    while(p){
        const char *q=strchr(p,'/');
        size_t len=q?(size_t)(q-p):strlen(p);
        if(!len||len>255||(len==1&&*p=='.')||(len==2&&p[0]=='.'&&p[1]=='.'))return 0;
        p=q?q+1:NULL;
    }
    return 1;
}
static int put(int fd,const char *p,unsigned n) {
    while(n){ssize_t m=write(fd,p,n);if(m<0&&errno==EINTR)continue;if(m<=0)return -1;n-=m;p+=m;}
    return 0;
}
static int extract(int in,const char *dir,char *error,size_t cap) {
    gzFile f=gzdopen(in,"rb");
    if(!f){close(in);snprintf(error,cap,"Archive open failed");return -1;}
    int root=open(dir,O_RDONLY|O_DIRECTORY|O_NOFOLLOW|O_CLOEXEC), rc=-1;
    int fd=-1,src=-1,phase=0; unsigned count=0; uint64_t total=0;
    unsigned char h[9]; char p[1402]="",target[2049],b[32768];
    __atomic_store_n(&progress,0,__ATOMIC_RELAXED);
    #define FAIL(msg) do{snprintf(error,cap,"%s (%.125s)",(msg),p);goto done;}while(0)
    #define READ(buf,n) do{if(gzread(f,buf,n)!=(int)(n))FAIL("Invalid system data");}while(0)
    if(root<0)FAIL(strerror(errno));
    READ(h,8);if(memcmp(h,"FALAK01\n",8))FAIL("Invalid header");
    for(;;){
        READ(h,9);if(!h[0])break;
        uint32_t len=h[1]+256u*h[2],size=h[5]+256u*h[6]+65536u*h[7]+16777216u*h[8];
        mode_t mode=(h[3]+256u*h[4])&0777;
        if(++count>160000||!len||len>=1400||size>512u*1024u*1024u)FAIL("Invalid record");
        READ(p,len);p[len]=0;
        if(strlen(p)!=len||!safe(p))FAIL("Invalid path");
        if(h[0]=='d' && phase==0 && !size){
            if(mkdirat(root,p,mode|0700))FAIL(strerror(errno));
        }else if(h[0]=='f'&&phase==0){
            if(total+size>1500u*1024u*1024u)FAIL("Image too large");
            fd=openat(root,p,O_WRONLY|O_NOFOLLOW|O_CLOEXEC|O_CREAT|O_EXCL,mode|0600);
            if(fd<0)FAIL(strerror(errno));
            while(size){
                unsigned n=size>sizeof(b)?sizeof(b):size;
                READ(b,n);
                if(put(fd,b,n))FAIL(strerror(errno));
                size-=n;total+=n;
            }
        }else if((h[0]=='h'||h[0]=='s')&&size&&size<sizeof(target)){
            READ(target,size);target[size]=0;
            if(strlen(target)!=size)FAIL("Invalid link");
            if(h[0]=='h'&&phase!=2){
                phase=1;
                if(!safe(target))FAIL("Invalid link");
                if(linkat(root,target,root,p,0)){
                    src=openat(root,target,O_RDONLY|O_NOFOLLOW|O_CLOEXEC);
                    struct stat s;
                    if(src<0||fstat(src,&s)||!S_ISREG(s.st_mode)||total+s.st_size>1500u*1024u*1024u)FAIL("Hardlink failed");
                    fd=openat(root,p,O_WRONLY|O_NOFOLLOW|O_CLOEXEC|O_CREAT|O_EXCL,(s.st_mode&0777)|0600);
                    if(fd<0)FAIL(strerror(errno));
                    ssize_t n;
                    while((n=read(src,b,sizeof(b)))>0){if(put(fd,b,n))FAIL(strerror(errno));total+=n;}
                    if(n<0)FAIL("Copy failed");
                    close(src);src=-1;
                }
            }else if(h[0]=='s'){
                phase=2;
                if(symlinkat(target,root,p))FAIL(strerror(errno));
            }else FAIL("Bad link order");
        }else FAIL("Unknown record");
        if(fd>=0){int result=close(fd);fd=-1;if(result<0)FAIL(strerror(errno));}
        __atomic_store_n(&progress,(int)count,__ATOMIC_RELAXED);
    }
    if(gzread(f,h,1)!=0)FAIL("Trailing data or checksum failure");
    rc=0;
done:
    if(src>=0)close(src);
    if(fd>=0)close(fd);
    if(root>=0)close(root);
    if(gzclose(f)!=Z_OK&&rc==0){snprintf(error,cap,"System checksum error");rc=-1;}
    return rc;
}
#ifdef __ANDROID__
JNIEXPORT jint JNICALL Java_pk_falak_linux_RuntimeKit_count(JNIEnv* e,jclass c){
    return __atomic_load_n(&progress,__ATOMIC_RELAXED);
}
JNIEXPORT jstring JNICALL Java_pk_falak_linux_RuntimeKit_unpack(JNIEnv*e,jclass c,jint desc,jlong start,jstring dir){
    char error[256]={0};const char *root=(*e)->GetStringUTFChars(e,dir,NULL);
    if(!root)return NULL;
    int in=dup(desc);
    if(in<0||lseek(in,(off_t)start,SEEK_SET)<0){
        snprintf(error,sizeof(error),"System data unavailable");
        if(in>=0)close(in);
    }else if(extract(in,root,error,sizeof(error))&&!*error)snprintf(error,sizeof(error),"Extraction failed");
    (*e)->ReleaseStringUTFChars(e,dir,root);
    for(int i=0;error[i];i++)if((unsigned char)error[i]>126)error[i]='?';
    return *error?(*e)->NewStringUTF(e,error):NULL;
}
#else
int main(int argc,char**argv) {
    if(argc<3)return 2;
    int fd=open(argv[1],O_RDONLY);
    if(fd<0)return 2;
    if(argc>=4&&lseek(fd,atoll(argv[3]),SEEK_SET)<0)return 2;
    char error[256]={0};int rc=extract(fd,argv[2],error,sizeof(error));
    printf("%d records. %s\n",progress,error);return rc!=0;
}
#endif
