// SPDX-License-Identifier: GPL-3.0-or-later
#include <stdint.h>
#include <stddef.h>
#define UART ((volatile uint32_t*)0x09000000UL)
static void putc(char c){while(UART[6]&(1u<<5)){} UART[0]=(uint32_t)c;}
static void print(const char *s){while(*s){if(*s=='\n')putc('\r');putc(*s++);}}
static int getc(void){if(UART[6]&(1u<<4))return -1;return UART[0]&255;}
static int equal(const char *a,const char *b){while(*a&&*a==*b){a++;b++;}return *a==*b;}
static int starts(const char *a,const char *b){while(*b){if(*a++!=*b++)return 0;}return 1;}
static void copy(char *d,const char *s,size_t n){size_t i=0;while(i+1<n&&s[i]){d[i]=s[i];i++;}d[i]=0;}
static void number(uint64_t n){char a[24];unsigned i=0;do{a[i++]=(char)('0'+n%10);n/=10;}while(n);while(i)putc(a[--i]);}
static uint64_t ticks(void){uint64_t n;__asm__ volatile("mrs %0, cntpct_el0":"=r"(n));return n;}
static uint64_t frequency(void){uint64_t n;__asm__ volatile("mrs %0, cntfrq_el0":"=r"(n));return n;}
static uint64_t start;
static unsigned char heap[65536] __attribute__((aligned(16)));
static size_t used;
static void *alloc(size_t n){if(n>sizeof(heap)-used)return 0;n=(n+15)&~(size_t)15;if(n>sizeof(heap)-used)return 0;void *p=heap+used;used+=n;return p;}
struct file {char name[24];char data[256];};
static struct file *files;
static unsigned count;
static void write_file(const char *s){
 char name[24];unsigned n=0;while(*s&&*s!=' '&&n<23)name[n++]=*s++;name[n]=0;
 if(!n||*s!=' '){print("usage: write NAME TEXT\n");return;}s++;
 unsigned i=0;while(i<count&&!equal(files[i].name,name))i++;
 if(i==count){if(count==16){print("file table full\n");return;}count++;copy(files[i].name,name,24);}
 copy(files[i].data,s,256);print("saved in RAM\n");
}
static void command(char *s){
 if(equal(s,"help"))print("help | about | uptime | mem | ls | write NAME TEXT | cat NAME | clear\n");
 else if(equal(s,"about"))print("AetherOS guest kernel 0.1 / AArch64 / QEMU virt / freestanding\n");
 else if(equal(s,"uptime")){uint64_t f=frequency();number(f?(ticks()-start)/f:0);print(" seconds\n");}
 else if(equal(s,"mem")){print("kernel arena used: ");number(used);print(" / 65536 bytes\n");}
 else if(equal(s,"ls")){for(unsigned i=0;i<count;i++){print(files[i].name);print("\n");}}
 else if(starts(s,"write "))write_file(s+6);
 else if(starts(s,"cat ")){unsigned i=0;while(i<count&&!equal(files[i].name,s+4))i++;if(i==count)print("not found\n");else{print(files[i].data);print("\n");}}
 else if(equal(s,"clear"))print("\033[2J\033[H");
 else if(*s)print("unknown command\n");
}
void kernel_main(void){
 start=ticks();files=alloc(sizeof(struct file)*16);
 if(!files){print("PANIC: file table\n");for(;;)__asm__ volatile("wfe");}
 write_file("welcome AetherOS guest kernel");
 print("AETHER_BOOT_OK\nAetherOS | independent ARM64 guest\nType help. RAM files are volatile.\naether> ");
 char line[320];unsigned n=0;
 for(;;){int c=getc();if(c<0){__asm__ volatile("yield");continue;}
 if(c=='\r'||c=='\n'){print("\n");line[n]=0;command(line);n=0;print("aether> ");}
 else if(c==8||c==127){if(n){n--;print("\b \b");}}
 else if(c>=32&&c<127&&n+1<sizeof(line)){line[n++]=(char)c;putc((char)c);}
 }
}
