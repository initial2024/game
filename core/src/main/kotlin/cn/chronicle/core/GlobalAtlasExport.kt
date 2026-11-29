package cn.chronicle.core

import kotlinx.serialization.json.*

/** Standard GeoJSON, not an A+ signed map. Only geographic simulation data is exported. */
object GlobalAtlasExport {
 fun territory(atlas:GlobalAtlas,c:GlobalCampaign?):String {
  val owners=GlobalCampaignEngine.owners(atlas,c)
  val names=atlas.countries.associate{it.id to it.sourceName}
  fun position(p:AtlasPoint)=buildJsonArray{add(p.lon);add(p.lat)}
  fun polygon(p:AtlasPolygon)=buildJsonArray{p.rings.forEach{ring->add(buildJsonArray{ring.forEach{add(position(it))}})}}
  return buildJsonObject{
   put("type","FeatureCollection")
   put("name","Chronicle simulated territory")
   c?.let{put("year",it.year);put("month",it.month+1)}
   put("features",buildJsonArray{
    for(r in atlas.regions){
     val owner=owners.getValue(r.id)
     add(buildJsonObject{
      put("type","Feature");put("id",r.id)
      put("properties",buildJsonObject{
       put("name",r.sourceName);put("owner",owner)
       put("owner_name",c?.countries?.get(owner)?.name?:names[owner]?:owner)
       put("source_owner",r.sourceOwner)
      })
      put("geometry",buildJsonObject{
       if(r.polygons.size==1){put("type","Polygon");put("coordinates",polygon(r.polygons.single()))}
       else{put("type","MultiPolygon");put("coordinates",buildJsonArray{r.polygons.forEach{add(polygon(it))}})}
      })
     })
    }
   })
  }.toString()
 }
}
