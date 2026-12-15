package dev.hkmap.companion;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import dev.hkmap.companion.RegionMap.Bounds;
import dev.hkmap.companion.RegionMap.Point;

public final class RoomLinksTest {
    public static void main(String[] args) throws Exception {
        var links = new RoomLinks();
        links.load(Files.newInputStream(Path.of("assets/passages.txt")));
        var rooms = new HashMap<String, Bounds>();
        // The two extra Peak sprites do not represent independent scenes.
        for (String n : "01 02 03 04 05 07 10 11 13 16 17 18 19 20 23 24 25 28 29 30 31 32 34 37".split(" ")) {
            rooms.put("Mines_"+n, Bounds.FULL);
        }
        var key = new RegionMap.Key("Live_1_1","Crystal_Peak","51");
        var map = new RegionMap(key,new byte[0],rooms,Map.of("Mines_18",List.of("Mines_11"),
                "Mines_11",List.of("Mines_13"),"Mines_13",List.of("Mines_20"),
                "Mines_20",List.of("Mines_23")), Bounds.FULL);
        for (String target : rooms.keySet()) {
            require(!links.routes(map,"Mines_18",target).isEmpty(),target);
        }
        var choices = links.routes(map,"Mines_18","Mines_23");
        require(!RoomLinks.estimated(map,choices.get(0)) && choices.get(0).size()==5,"Prefer walked");
        require(RoomLinks.estimated(map,choices.get(1)) && choices.get(1).size()==3,"Estimated alternative");
        require(map.routes("Mines_18","Mines_34").isEmpty(),"Never write back inferred links");
        var isolated = new RegionMap(key,new byte[0],
                Map.of("Mines_34",Bounds.FULL,"Mines_23",Bounds.FULL),Map.of(),Bounds.FULL);
        require(links.routes(isolated,"Mines_23","Mines_34").isEmpty(),"No reverse drop or hidden intermediate");
        require(!links.routes(isolated,"Mines_34","Mines_23").isEmpty(),"Downward drop");
        var field = new Bounds(.4,.4,.6,.6);
        var sprites = new RegionMap(key,new byte[0],
                Map.of("Mines_28",field,"Mines_28_b",field),Map.of(),Bounds.FULL);
        var hit = links.select(sprites,new Point(.37,.5),100,100,8,(x,y)-> x>=41?0xff131323:0);
        require(hit != null && hit.rooms().equals(List.of("Mines_28")) && field.contains(hit.point()),
                "Near miss snaps to the actual sprite");
        require(links.select(sprites,new Point(.5,.5),100,100,8,(x,y)->0)==null,"Empty space");
        require(links.select(sprites,new Point(.1,.1),100,100,8,(x,y)->-1)==null,"Outside layout");
        var shaft = new RoomGuide(320,200,(x,y) -> x>=140 && x<=177 ||
                (x<140 && y>=150) || (x>177 && y<=50) ? 0xff333344 : 0);
        var guide = shaft.plan(map,List.of("Mines_20"),new Point(.1,.85),new Point(.9,.15));
        require(guide.points().size()==4 && guide.points().get(1).x()>.43 &&
                guide.points().get(2).x()<.56,"Two bends through a shaft");
        System.out.println("24 mapped rooms, route priority, one-way paths, sprite taps and two bends passed.");
    }

    private static void require(boolean result,String message) {
        if (!result) throw new AssertionError(message);
    }
}
