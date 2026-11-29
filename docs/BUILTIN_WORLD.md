# 内置全球地理底图 v1

公开构建使用 Natural Earth 5.1.2 (1:110m, public domain).
- https://raw.githubusercontent.com/nvkelso/natural-earth-vector/v5.1.2/geojson/ne_110m_admin_0_countries.geojson
- https://raw.githubusercontent.com/nvkelso/natural-earth-vector/v5.1.2/geojson/ne_110m_populated_places_simple.geojson
- https://www.naturalearthdata.com/about/terms-of-use/

176 map units (Antarctica excluded), 243 source city points, 9,993 country ring vertices. Country-level coverage, not province-level. Boundaries reflect the source data, not historical borders, legal recognition or endorsement of disputed claims. Names and control in the game are fictional scenario state. Small islands/microstates may be omitted; coastal points may be unassigned.

0.8.1 起 Natural Earth 始终是默认内置地图。A+ 或个人地图仅通过“自定义地图”显式导入，不参与正式构建。旧个人资源路径仍被 .gitignore 排除；无需上传私人地图。已导入地图的内容寻址存档不自动替换；地图入口可显式切换内置地图，原自定义存档保留。Versioned public assets must stay immutable for save identity.
