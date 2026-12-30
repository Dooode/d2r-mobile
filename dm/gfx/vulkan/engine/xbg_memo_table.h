// A small table of results keyed by a block of plain bytes, for lookups that come thousands of times per frame (the pipeline
// memo in xbg_game.cpp). Idea from upstream pull request 357, with three differences: the entry used last is
// compared first, so a repeated key costs one comparison and no hash; the tags sit apart from the entries, so a lookup reads
// 16 bytes of tags and only the entries that match; and it has 128 sets of four instead of 64 of two, because with about a
// hundred live keys, drawn in the same order every frame, a set with one key too many loses all of its keys every time.
// Not thread-safe. A key must have no padding that is left unset (memset it before filling), or equal keys miss.
#pragma once
#include <cstddef>
#include <cstdint>
#include <cstring>
#include <type_traits>

inline uint64_t xbg_memo_hash64(const void *data,size_t n){
    const uint8_t *p=static_cast<const uint8_t*>(data);const uint64_t m=0x9e3779b97f4a7c15ull;
    uint64_t lane[4]={n,m,m*3,m*5};   // four at a time, because each multiplication waits for the one before it in its lane
    while(n>=32){uint64_t v[4];memcpy(v,p,32);for(int i=0;i<4;i++){lane[i]=(lane[i]^v[i])*m;lane[i]^=lane[i]>>29;}p+=32;n-=32;}
    uint64_t h=0;for(uint64_t l:lane)h=(h^l)*m,h^=h>>29;
    while(n>=8){uint64_t v;memcpy(&v,p,8);h=(h^v)*m;h^=h>>29;p+=8;n-=8;}   // the shift carries high bits down: a product alone never does
    while(n--)h=(h^*p++)*m;
    return h^(h>>32);
}
inline uint32_t xbg_memo_hash(const void *data,size_t n){const uint32_t r=uint32_t(xbg_memo_hash64(data,n));return r?r:1;}   // 0 marks an empty entry

template<class Key,class Value,uint32_t Sets> struct XbgMemoTable{
    static_assert(std::is_trivially_copyable<Key>::value,"Memo keys are compared byte by byte");
    static_assert(Sets && !(Sets&(Sets-1)),"The number of sets is a power of two");
    static constexpr uint32_t Ways=4;struct Entry{Key key;Value value;};
    uint32_t tag[Sets][Ways]{};uint8_t next[Sets]{};Entry entry[Sets][Ways]{};
    Entry *last=nullptr;uint32_t hash=0;   // hash: of the key that find() missed, 0 when it did not compute one
    uint64_t repeats=0,finds=0;            // hits on the entry used last / on another entry
    void clear(){memset(tag,0,sizeof tag);memset(next,0,sizeof next);last=nullptr;hash=0;}
    // others=false: only the entry used last, which is what the single-entry memo did
    const Value *find(const Key &k,bool others=true){
        hash=0;
        if(last && !memcmp(&last->key,&k,sizeof k)){++repeats;return &last->value;}
        if(!others)return nullptr;
        hash=xbg_memo_hash(&k,sizeof k);const uint32_t s=hash&(Sets-1);
        for(uint32_t w=0;w<Ways;w++)if(tag[s][w]==hash && !memcmp(&entry[s][w].key,&k,sizeof k)){last=&entry[s][w];++finds;return &last->value;}
        return nullptr;
    }
    // After a find() of the same key that missed
    void put(const Key &k,const Value &v){
        const uint32_t h=hash?hash:xbg_memo_hash(&k,sizeof k),s=h&(Sets-1);uint32_t w=Ways;
        for(uint32_t i=0;i<Ways;i++)if(tag[s][i]==h && !memcmp(&entry[s][i].key,&k,sizeof k))w=i;   // find(k,false) does not look here
        for(uint32_t i=0;i<Ways && w==Ways;i++)if(!tag[s][i])w=i;
        if(w==Ways){w=next[s];next[s]=uint8_t((w+1)%Ways);}
        tag[s][w]=h;entry[s][w].key=k;entry[s][w].value=v;last=&entry[s][w];hash=0;
    }
};
