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
// QEMU virt with the project's fixed 128 MiB RAM configuration.
// Reserve the first 16 MiB (firmware, kernel, stack and boot metadata).
#define PAGE_SIZE 4096UL
#define PAGE_BASE 0x41000000UL
#define PAGE_COUNT 28672U
static unsigned char page_map[PAGE_COUNT/8];
static unsigned free_pages=PAGE_COUNT;
static unsigned page_hint;
static int page_used(unsigned i){return (page_map[i/8]>>(i%8))&1;}
static void *page_alloc(void){
 if(!free_pages)return 0;
 for(unsigned k=0;k<PAGE_COUNT;k++){
  unsigned i=(page_hint+k)%PAGE_COUNT;
  if(!page_used(i)){
   page_map[i/8]|=(unsigned char)(1u<<(i%8));free_pages--;page_hint=(i+1)%PAGE_COUNT;
   unsigned char *p=(unsigned char *)(PAGE_BASE+(uintptr_t)i*PAGE_SIZE);
   for(unsigned j=0;j<PAGE_SIZE;j++)p[j]=0;
   return p;
  }
 }
 return 0;
}
static int page_free(void *p){
 uintptr_t a=(uintptr_t)p;
 if(a<PAGE_BASE||a>=PAGE_BASE+PAGE_COUNT*PAGE_SIZE||(a-PAGE_BASE)%PAGE_SIZE)return 0;
 unsigned i=(unsigned)((a-PAGE_BASE)/PAGE_SIZE);
 if(!page_used(i))return 0;
 page_map[i/8]&=(unsigned char)~(1u<<(i%8));free_pages++;page_hint=i;return 1;
}
static void page_test(void){
 unsigned before=free_pages;
 unsigned char *a=page_alloc(),*b=page_alloc();
 int ok=a&&b&&a!=b;
 if(ok){a[0]=42;a[PAGE_SIZE-1]=17;ok=b[0]==0&&a[0]==42&&a[PAGE_SIZE-1]==17;}
 if(a){if(!page_free(a))ok=0;if(page_free(a))ok=0;}
 if(b&&!page_free(b))ok=0;
 unsigned char *c=page_alloc();
 if(!c)ok=0;
 else{for(unsigned j=0;j<PAGE_SIZE;j++)if(c[j])ok=0;if(!page_free(c))ok=0;}
 if(free_pages!=before)ok=0;
 print(ok?"PAGE_TEST_OK\n":"PAGE_TEST_FAILED\n");
}

#define MAX_TASKS 8
struct task { unsigned id; unsigned active; uint64_t interval,next,runs; };
static struct task tasks[MAX_TASKS];
static unsigned next_id=1;
static unsigned cursor;
static uint64_t parse_unsigned(const char *s){
 uint64_t v=0;if(!*s)return 0;
 while(*s){if(*s<'0'||*s>'9'||v>1000000)return 0;v=v*10+(unsigned)(*s++-'0');}return v;
}
static void schedule(void){
 uint64_t now=ticks();
 for(unsigned i=0;i<MAX_TASKS;i++){
  unsigned slot=(cursor+i)%MAX_TASKS;struct task *t=&tasks[slot];
  if(t->active&&now>=t->next){t->runs++;t->next=now+t->interval;cursor=(slot+1)%MAX_TASKS;return;}
 }
}
static void spawn(const char *s){
 uint64_t ms=parse_unsigned(s);if(ms<10||ms>60000){print("usage: spawn MILLISECONDS (10..60000)\n");return;}
 for(unsigned i=0;i<MAX_TASKS;i++){if(!tasks[i].active){
  tasks[i]=(struct task){.id=next_id++,.active=1,.interval=frequency()*ms/1000,.next=ticks(),.runs=0};
  print("task ");number(tasks[i].id);print(" started\n");return;
 }}
 print("task table full\n");
}
static void ps(void){
 print("ID  RUNS\n");
 for(unsigned i=0;i<MAX_TASKS;i++)if(tasks[i].active){number(tasks[i].id);print("   ");number(tasks[i].runs);print("\n");}
}
static void kill_task(const char *s){
 uint64_t id=parse_unsigned(s);
 for(unsigned i=0;i<MAX_TASKS;i++)if(tasks[i].active&&tasks[i].id==id){tasks[i].active=0;print("task stopped\n");return;}
 print("task not found\n");
}
static void remove_file(const char *name){
 for(unsigned i=0;i<count;i++)if(equal(files[i].name,name)){
  --count;if(i!=count){copy(files[i].name,files[count].name,24);copy(files[i].data,files[count].data,256);}
  print("removed\n");return;
 }
 print("not found\n");
}
static void write_file(const char *s){
 char name[24];unsigned n=0;while(*s&&*s!=' '&&n<23)name[n++]=*s++;name[n]=0;
 if(!n||*s!=' '){print("usage: write NAME TEXT\n");return;}s++;
 unsigned i=0;while(i<count&&!equal(files[i].name,name))i++;
 if(i==count){if(count==16){print("file table full\n");return;}count++;copy(files[i].name,name,24);}
 copy(files[i].data,s,256);print("saved in RAM\n");
}
static void command(char *s){
 if(equal(s,"help"))print("help | about | uptime | mem | ls | write NAME TEXT | cat NAME | rm NAME | spawn MS | ps | kill ID | pages | pagetest | clear\n");
 else if(equal(s,"about"))print("AetherOS guest kernel 0.3 / AArch64 / QEMU virt / freestanding\n");
 else if(equal(s,"uptime")){uint64_t f=frequency();number(f?(ticks()-start)/f:0);print(" seconds\n");}
 else if(equal(s,"mem")){print("kernel arena used: ");number(used);print(" / 65536 bytes\n");}
 else if(equal(s,"ls")){for(unsigned i=0;i<count;i++){print(files[i].name);print("\n");}}
 else if(starts(s,"write "))write_file(s+6);
 else if(starts(s,"cat ")){unsigned i=0;while(i<count&&!equal(files[i].name,s+4))i++;if(i==count)print("not found\n");else{print(files[i].data);print("\n");}}
 else if(starts(s,"rm "))remove_file(s+3);
 else if(starts(s,"spawn "))spawn(s+6);
 else if(equal(s,"ps"))ps();
 else if(starts(s,"kill "))kill_task(s+5);
 else if(equal(s,"pages")){print("free physical pages: ");number(free_pages);print(" / ");number(PAGE_COUNT);print("\n");}
 else if(equal(s,"pagetest"))page_test();
 else if(equal(s,"clear"))print("\033[2J\033[H");
 else if(*s)print("unknown command\n");
}
void kernel_main(void){
 start=ticks();files=alloc(sizeof(struct file)*16);
 if(!files){print("PANIC: file table\n");for(;;)__asm__ volatile("wfe");}
 write_file("welcome AetherOS guest kernel");
 print("AETHER_BOOT_OK\nAetherOS | independent ARM64 guest\nType help. RAM files are volatile.\naether> ");
 char line[320];unsigned n=0;
 for(;;){schedule();int c=getc();if(c<0){__asm__ volatile("yield");continue;}
 if(c=='\r'||c=='\n'){print("\n");line[n]=0;command(line);n=0;print("aether> ");}
 else if(c==8||c==127){if(n){n--;print("\b \b");}}
 else if(c>=32&&c<127&&n+1<sizeof(line)){line[n++]=(char)c;putc((char)c);}
 }
}
