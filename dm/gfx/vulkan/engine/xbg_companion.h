// Second screen companion: the game's map as a picture of its own.
// Included once by xbg_game.cpp, after the pass and bind-cache definitions and before draw(). API: xbg_companion_size (xbg_game.h).
//
// The host puts a mark before and after the map's entries in the game's interface list (dm/host/dm_companion_mark.h). draw() hands every interface
// quad to mark() first. Between the two marks each draw is prepared as usual, and its finished bindings are kept. After the interface pass, or right
// away when no pass is open, flush() draws them again into a picture of its own size: only viewport and scissor differ, so the map is sharp at any
// size, and no pass is split for it. The picture then goes to a buffer that the CPU can read, and a thread of the front end shows it.
// - A new picture at most every interval_ns. In between, a map that is meant for the second screen only is skipped before any work is done.
// - Three buffers. The reader holds one, the GPU writes one, the newest finished one waits.
// - A submission in the middle of the map drops that picture, and the last one stays on the second screen.
#include "../../../host/dm_companion_mark.h"
namespace companion {
struct Rec{VkPipeline pipe;VkPipelineLayout layout;VkDescriptorSet set;uint32_t off_at,noff,vb_at,nvb;VkBuffer ib;VkDeviceSize ibo;VkIndexType it;
    bool indexed;uint32_t count,instances,first,first_instance;int32_t base_vertex;VkViewport vp;VkRect2D sc;};
struct Vb{uint32_t binding;VkBuffer buffer;VkDeviceSize offset;};
enum State{FREE,GPU,READY,HELD};
struct Out{VkBuffer buffer{};VkDeviceMemory memory{};uint8_t *mapped=nullptr;State state=FREE;uint64_t number=0;const Slot *slot=nullptr;};
struct Target{uint32_t w=0,h=0;VkFormat format{};VkImage image{};VkDeviceMemory memory{};VkImageView view{};VkRenderPass pass{};VkFramebuffer fb{};bool coherent=true,fresh=true;Out out[3];
    ~Target(){for(auto &o:out){if(o.buffer)vkDestroyBuffer(cfg.device,o.buffer,nullptr);if(o.memory)vkFreeMemory(cfg.device,o.memory,nullptr);}
        if(fb)vkDestroyFramebuffer(cfg.device,fb,nullptr);if(pass)vkDestroyRenderPass(cfg.device,pass,nullptr);if(view)vkDestroyImageView(cfg.device,view,nullptr);
        if(image)vkDestroyImage(cfg.device,image,nullptr);if(memory)vkFreeMemory(cfg.device,memory,nullptr);}};
constexpr uint64_t interval_ns=30000000;   // every second frame at 60 a second
std::atomic<uint64_t> want_size{0};        // width << 32 | height, 0 = off
std::mutex &mu=*new std::mutex;std::condition_variable &cv=*new std::condition_variable;   // never destroyed, like the target: the reader's thread may outlive main()
std::shared_ptr<Target> &target=*new std::shared_ptr<Target>,&held_target=*new std::shared_ptr<Target>;int held=-1;uint64_t number=0,taken=0;   // under mu
// graphics thread only
std::vector<Rec> recs;std::vector<uint32_t> offs;std::vector<Vb> vbs;
bool inside=false,hide=false,recording=false,complete=false,refused=false;VkCommandBuffer cmd{};uint64_t begun=0,last_ns=0;float rect[4]{};uint32_t src_w=0,src_h=0;VkFormat src_format{};
uint64_t pictures=0,dropped=0,skipped=0;

inline bool on(){return want_size.load(std::memory_order_relaxed)!=0;}
void drop(){if(recording || complete)++dropped;recording=complete=false;recs.clear();offs.clear();vbs.clear();}
void flush(VkCommandBuffer c);

// True: this draw is a mark, or belongs to a map that nobody needs in this frame, and is not drawn.
bool mark(int count,bool indexed){
    if(inside && begun!=stats.presents.load(std::memory_order_relaxed)){inside=false;drop();}   // the second mark never came
    if(count==4 && !indexed && state.stream[0].stride==20 && state.vb[0].address && state.vb[0].size>=DM_MARK_VERTEX_BYTES){
        float r[4];int kind=dm_mark_read(reinterpret_cast<const void*>(state.vb[0].address),r);
        if(kind==DM_MARK_END){
            if(inside && recording && !recs.empty()){recording=false;complete=true;if(!open_pass.cmd)flush(cmd);}else drop();
            inside=false;return true;
        }
        if(kind!=DM_MARK_NONE){
            drop();inside=true;hide=kind==DM_MARK_MAP_ONLY && !refused;begun=stats.presents.load(std::memory_order_relaxed);memcpy(rect,r,sizeof rect);
            const uint64_t now=timing_clock();recording=!refused && now-last_ns>=interval_ns && rect[2]>rect[0] && rect[3]>rect[1];if(recording)last_ns=now;
            return true;
        }
    }
    if(inside && hide && !recording){++skipped;return true;}
    return false;
}
// The draw is ready to be recorded. True: it is for the second screen only.
bool keep(const Commands &c,const Pass &p,VkPipeline pipe,const Descriptors &d,const VkViewport &vp,const VkRect2D &sc,const Vb *vb,uint32_t nvb,const Buffer *ib,VkIndexType it,int count,uint32_t instances,int first,uint32_t first_instance,const p_draw_idx *indexed){
    if(!inside)return false;
    if(recording){
        if(recs.empty()){
            const view_t *v=state.rt.n==1 && state.rt.has_cview[0]?&state.rt.cview[0]:nullptr;src_format=p.images.n==1?p.images.v[0]->view_format(v):VK_FORMAT_UNDEFINED;
            if(p.images.n!=1 || p.color_slots!=1 || p.samples!=VK_SAMPLE_COUNT_1_BIT || (src_format!=VK_FORMAT_R8G8B8A8_UNORM && src_format!=VK_FORMAT_R8G8B8A8_SRGB)){
                refused=true;recording=hide=false;xbg_logf("NVN companion: the interface pass has %u attachments, format %d, %d samples, so there is no map for the second screen and it stays on the main one",p.images.n,int(src_format),int(p.samples));return false;}
            cmd=c.command;src_w=p.width;src_h=p.height;
        }
        if(cmd!=c.command || p.width!=src_w || p.height!=src_h){drop();return hide;}
        Rec r{};r.pipe=pipe;r.layout=d.pipeline_layout;r.set=d.set;r.off_at=uint32_t(offs.size());r.noff=uint32_t(d.dynamic_offsets.size());offs.insert(offs.end(),d.dynamic_offsets.begin(),d.dynamic_offsets.end());
        r.vb_at=uint32_t(vbs.size());r.nvb=nvb;vbs.insert(vbs.end(),vb,vb+nvb);r.vp=vp;r.sc=sc;r.count=uint32_t(count);
        if(indexed){r.indexed=true;r.ib=ib->buffer;r.ibo=ib->offset;r.it=it;r.instances=indexed->instances;r.base_vertex=indexed->base_vertex;r.first_instance=uint32_t(indexed->base_instance);}
        else{r.instances=instances;r.first=uint32_t(first);r.first_instance=first_instance;}
        recs.push_back(r);
    }
    return hide;
}
std::shared_ptr<Target> make_target(uint32_t w,uint32_t h){
    auto t=std::make_shared<Target>();t->w=w;t->h=h;t->format=src_format;
    VkImageCreateInfo ii{VK_STRUCTURE_TYPE_IMAGE_CREATE_INFO};ii.imageType=VK_IMAGE_TYPE_2D;ii.format=src_format;ii.extent={w,h,1};ii.mipLevels=ii.arrayLayers=1;ii.samples=VK_SAMPLE_COUNT_1_BIT;ii.tiling=VK_IMAGE_TILING_OPTIMAL;ii.usage=VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT|VK_IMAGE_USAGE_TRANSFER_SRC_BIT;VK(vkCreateImage(cfg.device,&ii,nullptr,&t->image));
    VkMemoryRequirements q;vkGetImageMemoryRequirements(cfg.device,t->image,&q);VkMemoryAllocateInfo a{VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO};a.allocationSize=q.size;a.memoryTypeIndex=memory_type(q.memoryTypeBits,VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);VK(vkAllocateMemory(cfg.device,&a,nullptr,&t->memory));VK(vkBindImageMemory(cfg.device,t->image,t->memory,0));
    VkImageViewCreateInfo vi{VK_STRUCTURE_TYPE_IMAGE_VIEW_CREATE_INFO};vi.image=t->image;vi.viewType=VK_IMAGE_VIEW_TYPE_2D;vi.format=src_format;vi.subresourceRange={VK_IMAGE_ASPECT_COLOR_BIT,0,1,0,1};VK(vkCreateImageView(cfg.device,&vi,nullptr,&t->view));
    // Same attachments and dependencies as create_pass gives the interface pass, so its pipelines fit. Only the load operation differs
    VkAttachmentDescription ad{};ad.format=src_format;ad.samples=VK_SAMPLE_COUNT_1_BIT;ad.loadOp=VK_ATTACHMENT_LOAD_OP_CLEAR;ad.storeOp=VK_ATTACHMENT_STORE_OP_STORE;ad.stencilLoadOp=VK_ATTACHMENT_LOAD_OP_DONT_CARE;ad.stencilStoreOp=VK_ATTACHMENT_STORE_OP_DONT_CARE;ad.initialLayout=ad.finalLayout=VK_IMAGE_LAYOUT_GENERAL;
    VkAttachmentReference ref{0,VK_IMAGE_LAYOUT_GENERAL};VkSubpassDescription sub{};sub.pipelineBindPoint=VK_PIPELINE_BIND_POINT_GRAPHICS;sub.colorAttachmentCount=1;sub.pColorAttachments=&ref;
    VkRenderPassCreateInfo rp{VK_STRUCTURE_TYPE_RENDER_PASS_CREATE_INFO};rp.attachmentCount=1;rp.pAttachments=&ad;rp.subpassCount=1;rp.pSubpasses=&sub;rp.dependencyCount=2;rp.pDependencies=pass_dependencies;VK(vkCreateRenderPass(cfg.device,&rp,nullptr,&t->pass));
    VkFramebufferCreateInfo fi{VK_STRUCTURE_TYPE_FRAMEBUFFER_CREATE_INFO};fi.renderPass=t->pass;fi.attachmentCount=1;fi.pAttachments=&t->view;fi.width=w;fi.height=h;fi.layers=1;VK(vkCreateFramebuffer(cfg.device,&fi,nullptr,&t->fb));
    for(auto &o:t->out){VkBufferCreateInfo bi{VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO};bi.size=VkDeviceSize(w)*h*4;bi.usage=VK_BUFFER_USAGE_TRANSFER_DST_BIT;VK(vkCreateBuffer(cfg.device,&bi,nullptr,&o.buffer));
        vkGetBufferMemoryRequirements(cfg.device,o.buffer,&q);a.allocationSize=q.size;a.memoryTypeIndex=find_memory(q.memoryTypeBits,VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT,VK_MEMORY_PROPERTY_HOST_CACHED_BIT);
        t->coherent=(memories.memoryTypes[a.memoryTypeIndex].propertyFlags&VK_MEMORY_PROPERTY_HOST_COHERENT_BIT)!=0;
        VK(vkAllocateMemory(cfg.device,&a,nullptr,&o.memory));VK(vkBindBufferMemory(cfg.device,o.buffer,o.memory,0));void *m=nullptr;VK(vkMapMemory(cfg.device,o.memory,0,VK_WHOLE_SIZE,0,&m));o.mapped=static_cast<uint8_t*>(m);}
    xbg_logf("NVN companion: map picture %ux%u, format %d, interface %ux%u",w,h,int(src_format),src_w,src_h);
    return t;
}
void flush(VkCommandBuffer c){
    complete=false;const uint64_t size=want_size.load();
    if(!size || c!=cmd || recs.empty()){drop();return;}
    const uint32_t w=uint32_t(size>>32),h=uint32_t(size);std::shared_ptr<Target> t;Out *o=nullptr;
    {std::lock_guard<std::mutex> l(mu);if(!target || target->w!=w || target->h!=h || target->format!=src_format){auto old=target;if(old)retire_object(old);target=make_target(w,h);}
     t=target;for(auto &x:t->out)if(x.state==FREE){o=&x;break;}
     if(!o)for(auto &x:t->out)if(x.state==READY && (!o || x.number<o->number))o=&x;   // finished, but nobody took it
     if(o){o->state=GPU;o->slot=&slots[slot_index];o->number=++number;}}
    if(!o){++dropped;recs.clear();offs.clear();vbs.clear();return;}
    // The covered part of the interface fills the picture and keeps its shape; what sticks out on two sides is cut off
    const float rw=(rect[2]-rect[0])*float(src_w),rh=(rect[3]-rect[1])*float(src_h),k=std::max(float(w)/rw,float(h)/rh),dx=float(w)/2-(rect[0]*float(src_w)+rw/2)*k,dy=float(h)/2-(rect[1]*float(src_h)+rh/2)*k;
    if(t->fresh){t->fresh=false;VkImageMemoryBarrier b{VK_STRUCTURE_TYPE_IMAGE_MEMORY_BARRIER};b.oldLayout=VK_IMAGE_LAYOUT_UNDEFINED;b.newLayout=VK_IMAGE_LAYOUT_GENERAL;b.image=t->image;b.srcQueueFamilyIndex=b.dstQueueFamilyIndex=VK_QUEUE_FAMILY_IGNORED;b.subresourceRange={VK_IMAGE_ASPECT_COLOR_BIT,0,1,0,1};b.dstAccessMask=VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT;
        vkCmdPipelineBarrier(c,VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT,0,0,nullptr,0,nullptr,1,&b);}
    VkClearValue clear{};clear.color.float32[0]=0.035f;clear.color.float32[1]=0.031f;clear.color.float32[2]=0.027f;clear.color.float32[3]=1;
    VkRenderPassBeginInfo b{VK_STRUCTURE_TYPE_RENDER_PASS_BEGIN_INFO};b.renderPass=t->pass;b.framebuffer=t->fb;b.renderArea.extent={w,h};b.clearValueCount=1;b.pClearValues=&clear;vkCmdBeginRenderPass(c,&b,VK_SUBPASS_CONTENTS_INLINE);
    const Rec *prev=nullptr;VkViewport last_vp{};VkRect2D last_sc{};VkBuffer bound[16]{};VkDeviceSize bound_off[16]{};
    for(const Rec &r:recs){
        VkViewport vp=r.vp;vp.x=vp.x*k+dx;vp.y=vp.y*k+dy;vp.width*=k;vp.height*=k;
        const float x0=std::max(0.f,float(r.sc.offset.x)*k+dx),y0=std::max(0.f,float(r.sc.offset.y)*k+dy),x1=std::min(float(w),(float(r.sc.offset.x)+float(r.sc.extent.width))*k+dx),y1=std::min(float(h),(float(r.sc.offset.y)+float(r.sc.extent.height))*k+dy);
        if(!(x1>x0 && y1>y0))continue;
        VkRect2D sc{{int32_t(x0),int32_t(y0)},{0,0}};sc.extent.width=std::min(w,uint32_t(std::ceil(x1)))-uint32_t(sc.offset.x);sc.extent.height=std::min(h,uint32_t(std::ceil(y1)))-uint32_t(sc.offset.y);
        if(!prev || prev->pipe!=r.pipe)vkCmdBindPipeline(c,VK_PIPELINE_BIND_POINT_GRAPHICS,r.pipe);
        if(!prev || prev->layout!=r.layout || prev->set!=r.set || prev->noff!=r.noff || (r.noff && memcmp(&offs[prev->off_at],&offs[r.off_at],r.noff*4)))vkCmdBindDescriptorSets(c,VK_PIPELINE_BIND_POINT_GRAPHICS,r.layout,0,1,&r.set,r.noff,r.noff?&offs[r.off_at]:nullptr);
        if(!prev || memcmp(&vp,&last_vp,sizeof vp)){vkCmdSetViewport(c,0,1,&vp);last_vp=vp;}
        if(!prev || memcmp(&sc,&last_sc,sizeof sc)){vkCmdSetScissor(c,0,1,&sc);last_sc=sc;}
        for(uint32_t i=0;i<r.nvb;i++){const Vb &v=vbs[r.vb_at+i];if(v.binding<16 && bound[v.binding]==v.buffer && bound_off[v.binding]==v.offset)continue;vkCmdBindVertexBuffers(c,v.binding,1,&v.buffer,&v.offset);if(v.binding<16){bound[v.binding]=v.buffer;bound_off[v.binding]=v.offset;}}
        if(r.indexed){vkCmdBindIndexBuffer(c,r.ib,r.ibo,r.it);vkCmdDrawIndexed(c,r.count,r.instances,0,r.base_vertex,r.first_instance);}else vkCmdDraw(c,r.count,r.instances,r.first,r.first_instance);
        prev=&r;
    }
    vkCmdEndRenderPass(c);bind_cache_reset();   // the pass's own dependency makes the picture readable for the copy
    VkBufferImageCopy copy{};copy.imageSubresource={VK_IMAGE_ASPECT_COLOR_BIT,0,0,1};copy.imageExtent={w,h,1};vkCmdCopyImageToBuffer(c,t->image,VK_IMAGE_LAYOUT_GENERAL,o->buffer,1,&copy);
    VkMemoryBarrier hb{VK_STRUCTURE_TYPE_MEMORY_BARRIER};hb.srcAccessMask=VK_ACCESS_TRANSFER_WRITE_BIT;hb.dstAccessMask=VK_ACCESS_HOST_READ_BIT;vkCmdPipelineBarrier(c,VK_PIPELINE_STAGE_TRANSFER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,1,&hb,0,nullptr,0,nullptr);
    ++pictures;recs.clear();offs.clear();vbs.clear();
}
void pass_ended(VkCommandBuffer c){if(complete && c==cmd)flush(c);}
void submitting(){
    if(recording || complete)drop();   // open passes have ended, so a complete map is already flushed
    if(!on() && number){std::lock_guard<std::mutex> l(mu);if(target){retire_object(target);target.reset();}}   // switched off: give the memory back
}
void retired(const Slot &s){
    if(!number)return;
    std::lock_guard<std::mutex> l(mu);if(!target)return;bool any=false;
    for(auto &o:target->out)if(o.state==GPU && o.slot==&s){o.state=READY;o.slot=nullptr;any=true;}
    if(any)cv.notify_all();
}
void shutdown(){drop();std::lock_guard<std::mutex> l(mu);target.reset();}
}
extern "C" void xbg_companion_size(uint32_t width,uint32_t height){
    companion::want_size.store(width && height && width<=4096 && height<=4096?uint64_t(width)<<32|height:0);companion::cv.notify_all();
}
extern "C" const void *xbg_companion_take(uint32_t timeout_ms,uint32_t *width,uint32_t *height){
    using namespace companion;std::unique_lock<std::mutex> l(mu);if(held>=0)return nullptr;
    auto newest=[]{int best=-1;if(target)for(int i=0;i<3;i++)if(target->out[i].state==READY && target->out[i].number>taken && (best<0 || target->out[i].number>target->out[best].number))best=i;return best;};
    int i=-1;cv.wait_for(l,std::chrono::milliseconds(timeout_ms),[&]{return (i=newest())>=0 || !on();});if(i<0)return nullptr;
    Out &o=target->out[i];for(auto &x:target->out)if(x.state==READY && x.number<o.number)x.state=FREE;
    o.state=HELD;held=i;held_target=target;taken=o.number;*width=target->w;*height=target->h;
    if(!target->coherent){VkMappedMemoryRange r{VK_STRUCTURE_TYPE_MAPPED_MEMORY_RANGE};r.memory=o.memory;r.size=VK_WHOLE_SIZE;vkInvalidateMappedMemoryRanges(cfg.device,1,&r);}
    return o.mapped;
}
extern "C" void xbg_companion_give_back(void){
    using namespace companion;std::shared_ptr<Target> t;std::lock_guard<std::mutex> l(mu);if(held<0)return;held_target->out[held].state=FREE;held=-1;t.swap(held_target);
}
