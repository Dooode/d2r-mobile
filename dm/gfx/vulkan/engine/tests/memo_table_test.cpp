// The table behind the pipeline memo: hits, replacement, clearing, and that it never returns another key's value.
#include "../xbg_memo_table.h"
#include <cstdio>
#include <cstdlib>
#include <map>
#include <memory>
#include <utility>

namespace {
struct Key{uint64_t shader;uint32_t state[90];};
struct Value{uint64_t pipeline;uint32_t bindings;};
int checks=0;
void require(bool ok,const char *what){++checks;if(!ok){printf("FAIL %s\n",what);exit(1);}}
Key make(uint32_t n){Key k;memset(&k,0,sizeof k);k.shader=0x7000000000ull+n*64ull;k.state[n%90]=n;return k;}
Value value(uint32_t n){return {n+1ull,n};}
}
int main(){
    auto big=std::make_unique<XbgMemoTable<Key,Value,128>>();auto &t=*big;
    require(!t.find(make(1)),"an empty table has nothing");
    require(!t.find(make(0)),"not even the all-zero state");
    t.put(make(0),value(0));t.find(make(1));t.put(make(1),value(1));
    require(t.find(make(1)) && t.find(make(1))->pipeline==2 && t.repeats==2 && t.finds==0,"the entry used last answers without a search");
    require(t.find(make(0)) && t.find(make(0))->pipeline==1 && t.finds==1 && t.repeats==3,"an older one is found, then is the last");
    require(!t.find(make(1),false),"with the search off only the last entry counts");
    t.put(make(1),value(1));require(t.find(make(1),false) && t.find(make(1))->pipeline==2,"put after such a miss does not disturb the others");
    require(t.find(make(0))->pipeline==1,"the first entry is still there");
    {unsigned n=0;for(auto &s:t.tag)for(uint32_t h:s)n+=h!=0;require(n==2,"putting a known key again takes no second place");}
    Key near=make(1);near.state[89]^=0x80000000u;require(!t.find(near),"one bit at the end makes another key");
    t.clear();require(!t.find(make(1)) && !t.find(make(0)) && !t.last,"nothing survives clear, the last entry neither");

    // As many live keys as a busy scene has pipelines: after the first round nearly all are found again.
    t.repeats=t.finds=0;for(int round=0;round<5;round++)for(uint32_t n=1;n<=120;n++){const Key k=make(n);const Value *v=t.find(k);if(v)require(v->pipeline==n+1ull,"right value");else t.put(k,value(n));}
    require(t.finds+t.repeats>=4*120*98/100,"at least 98% of repeated keys are found");

    // Far more keys than places, against a map: an answer may be missing, never wrong.
    auto small=std::make_unique<XbgMemoTable<Key,Value,2>>();auto &s=*small;std::map<uint32_t,uint64_t> truth;uint32_t seed=1;unsigned hits=0,generation=0;
    for(int i=0;i<200000;i++){seed=seed*1103515245u+12345u;const uint32_t n=(seed>>16)%40;const bool others=(seed>>8)%4!=0;
        if((seed>>12)%5000==0){s.clear();truth.clear();++generation;}
        const Key k=make(n);const Value *v=s.find(k,others);
        if(v){++hits;require(truth.count(n) && v->pipeline==truth[n] && v->bindings==n,"never a stale or foreign value");}
        else{Value fresh{(uint64_t(generation)<<32)|(n+1),n};s.put(k,fresh);truth[n]=fresh.pipeline;}}
    require(hits>1000 && generation>5,"the random run had hits and clears");
    // The hash alone, as the descriptor maps use it: every length and every single bit counts, and buckets fill evenly.
    {uint64_t words[50];for(int i=0;i<50;i++)words[i]=0x7000000000ull+uint64_t(i)*64;std::map<uint64_t,int> seen;
     for(size_t n=0;n<=50;n++)++seen[xbg_memo_hash64(words,n*8)];
     const uint64_t base=xbg_memo_hash64(words,sizeof words);
     for(int i=0;i<50;i++)for(int b=0;b<64;b++){words[i]^=1ull<<b;const uint64_t h=xbg_memo_hash64(words,sizeof words);words[i]^=1ull<<b;require(h!=base,"a changed bit changes the hash");++seen[h];}
     require(seen.size()==51+50*64,"no two of 3251 near keys share a hash");
     unsigned fill[64]={};for(auto &h:seen)++fill[h.first&63];for(unsigned f:fill)require(f>20 && f<90,"low bits are spread");
     std::swap(words[0],words[4]);require(xbg_memo_hash64(words,sizeof words)!=base,"order counts within a lane");}
    printf("PASS memo table: %d checks, %u hits and %u clears in the random run\n",checks,hits,generation);return 0;
}
