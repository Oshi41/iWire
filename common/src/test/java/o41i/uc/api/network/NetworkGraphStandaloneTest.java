package o41i.uc.api.network;

import java.nio.file.*;
import java.util.*;

/** Dependency-free verification suite. Also invoked from JUnit in the full repository. */
public final class NetworkGraphStandaloneTest {
    private static int assertions;
    private static void check(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
    public static void main(String[] args) throws Exception {
        assertions=0; identity(); dormant(); cache(); limits(); snapshots(); randomOracle(); settings();
        System.out.println("PASS: 7 suites, "+assertions+" assertions");
    }
    private static void identity(){
        var g=new NetworkGraph<Integer>(); var oldest=g.add(0,true);g.add(1,true);g.connect(0,1);
        var other=g.add(2,true);g.add(3,true);g.connect(2,3);g.connect(1,2);
        check(g.id(3).equals(oldest),"older equal size wins");check(!g.ids().contains(other),"loser retired");
        var larger=new NetworkGraph<Integer>();var small=larger.add(0,true);var big=larger.add(1,true);larger.add(2,true);larger.connect(1,2);larger.connect(0,1);
        check(larger.id(0).equals(big)&&!larger.ids().contains(small),"larger wins");
        g.add(4,true);g.connect(3,4);g.disconnect(1,2);
        check(g.id(2).equals(oldest)&&g.id(0).equals(g.id(1))&&!g.id(0).equals(oldest),"largest split keeps identity");
        var id=g.id(2);g.connect(2,4);g.disconnect(2,3);check(g.id(3).equals(id),"cycle edge removal preserves identity");
        g.remove(4);check(!g.contains(4)&&!g.id(2).equals(g.id(3)),"articulation removal splits");
    }
    private static void dormant(){
        var g=new NetworkGraph<Integer>();for(int i=0;i<4;i++){g.add(i,true);if(i>0)g.connect(i-1,i);}var id=g.id(0);
        check(g.route(0,3,2048,100).reachable(),"initial path");g.setActive(1,false);
        check(g.id(3).equals(id)&&g.members(id).size()==4,"unload preserves topology and UUID");
        check(!g.route(0,3,2048,100).reachable(),"no dormant path");g.setActive(1,true);
        check(g.route(0,3,2048,100).reachable(),"reload resumes route");g.setActive(1,false);g.setActive(1,true);g.remove(1);
        check(!g.id(0).equals(g.id(3)),"verified broken route splits");
    }
    private static void cache(){
        var g=new NetworkGraph<Integer>();for(int i=0;i<4;i++){g.add(i,true);if(i>0)g.connect(i-1,i);}g.add(9,true);
        g.route(0,3,8,100);long searches=g.metrics().searches();g.route(0,2,8,100);
        check(g.metrics().searches()==searches&&g.metrics().cacheHits()==1,"one BFS serves multiple destinations");
        g.setActive(9,false);g.route(0,3,8,100);check(g.metrics().searches()==searches,"unrelated component does not invalidate");
        g.connect(0,1);g.setActive(0,true);g.route(0,3,8,100);check(g.metrics().searches()==searches,"duplicate events do not invalidate");
        g.setActive(2,false);check(!g.route(0,3,8,100).reachable()&&g.metrics().searches()==searches+1,"activity invalidates");
        g.setActive(2,true);check(g.route(0,3,8,100).reachable(),"negative cache invalidates");
    }
    private static void limits(){
        var g=new NetworkGraph<Integer>();for(int i=0;i<=2050;i++){g.add(i,true);if(i>0)g.connect(i-1,i);}
        check(g.route(0,2048,2048,65536).hops()==2048,"inclusive hop cap");check(!g.route(0,2049,2048,65536).reachable(),"reject over hop cap");
        check(!g.route(0,10,2048,5).reachable(),"visit cap");check(g.route(0,4,2048,5).reachable(),"bounded prefix remains usable");
        check(g.route(0,0,0,1).reachable(),"same conduit supports local endpoints");
    }
    private static void snapshots(){
        var g=new NetworkGraph<Integer>();g.add(0,true);g.add(1,true);g.connect(0,1);var id=g.id(0);
        var restored=NetworkGraph.restore(g.snapshot());check(id.equals(restored.id(1)),"UUID persisted");check(!restored.active(0)&&!restored.route(0,1,4,10).reachable(),"all restored vertices dormant");
        restored.setActive(0,true);restored.setActive(1,true);check(restored.route(0,1,4,10).reachable(),"restored edge works");
        try{NetworkGraph.restore(List.of(new NetworkGraph.SavedComponent<>(UUID.randomUUID(),1,List.of(0,1),List.of())));throw new AssertionError("corrupt component accepted");}catch(IllegalArgumentException expected){assertions++;}
    }
    private static Set<Integer> oracle(Map<Integer,Set<Integer>> adj, Set<Integer> active,int start,boolean onlyActive,int depth){
        var seen=new HashSet<Integer>();if(!adj.containsKey(start)||(onlyActive&&!active.contains(start)))return seen;
        var queue=new ArrayDeque<int[]>();queue.add(new int[]{start,0});seen.add(start);
        while(!queue.isEmpty()){var p=queue.remove();if(p[1]>=depth)continue;for(int n:adj.get(p[0]))if((!onlyActive||active.contains(n))&&seen.add(n))queue.add(new int[]{n,p[1]+1});}return seen;
    }
    private static void randomOracle(){
        var r=new Random(41231);var g=new NetworkGraph<Integer>();var adj=new HashMap<Integer,Set<Integer>>();var active=new HashSet<Integer>();
        for(int step=0;step<2500;step++){
            int a=r.nextInt(35),b=r.nextInt(35);switch(r.nextInt(5)){
                case 0 -> {g.add(a,true);adj.computeIfAbsent(a,x->new HashSet<>());active.add(a);}
                case 1 -> {g.remove(a);if(adj.containsKey(a)){for(int n:adj.remove(a))adj.get(n).remove(a);}active.remove(a);}
                case 2 -> {g.connect(a,b);if(a!=b&&adj.containsKey(a)&&adj.containsKey(b)){adj.get(a).add(b);adj.get(b).add(a);}}
                case 3 -> {g.disconnect(a,b);if(adj.containsKey(a)&&adj.containsKey(b)){adj.get(a).remove(b);adj.get(b).remove(a);}}
                case 4 -> {boolean v=r.nextBoolean();g.setActive(a,v);if(adj.containsKey(a)){if(v)active.add(a);else active.remove(a);}}
            }
            check(g.keys().equals(adj.keySet()),"vertex agreement at "+step);
            for(int x:adj.keySet()){
                check(g.neighbors(x).equals(adj.get(x)),"edge agreement");check(g.active(x)==active.contains(x),"active agreement");
                check(g.members(g.id(x)).equals(oracle(adj,active,x,false,100)),"component agreement at "+step);
                int y=r.nextInt(35);check(g.route(x,y,5,100).reachable()==oracle(adj,active,x,true,5).contains(y),"loaded path agreement at "+step);
            }
            int members=g.ids().stream().mapToInt(id->g.members(id).size()).sum();check(members==adj.size(),"unique ownership");
        }
    }
    private static void settings() throws Exception {
        var dir=Files.createTempDirectory("uc-network-test");var file=dir.resolve("settings.properties");
        try{var defaults=NetworkSettings.defaults();var loaded=NetworkSettings.load(file);check(loaded.maxPathHops()==defaults.maxPathHops()&&loaded.maxVisited()==defaults.maxVisited(),"config defaults");Files.writeString(file,"maxPathHops=32\nmaxVisited=100\n");check(NetworkSettings.load(file).maxPathHops()==32,"configured hop cap");Files.writeString(file,"maxPathHops=-1\n");try{NetworkSettings.load(file);throw new AssertionError("invalid config accepted");}catch(IllegalArgumentException expected){assertions++;}}finally{Files.deleteIfExists(file);Files.deleteIfExists(dir);}
    }
}
