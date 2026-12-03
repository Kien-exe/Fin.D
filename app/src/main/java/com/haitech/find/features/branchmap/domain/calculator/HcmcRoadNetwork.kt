package com.haitech.find.features.branchmap.domain.calculator

import com.haitech.find.features.branchmap.domain.contract.GeoPoint

data class RoadNode(
    val id: String,
    val location: GeoPoint,
)

data class RoadEdge(
    val fromId: String,
    val toId: String,
    val distanceMeters: Int,
)

/**
 * Đồ thị mạng lưới đường bộ & cầu thực tế tại TP.HCM dùng cho fallback offline/emulator
 * khi chưa kết nối được Google Directions hoặc OSRM.
 *
 * Các tuyến qua sông (Sài Gòn, Kênh Tẻ, Tàu Hủ - Bến Nghé, Thị Nghè) bắt buộc đi qua cầu,
 * loại bỏ hoàn toàn việc nối thẳng "đường chim bay" xuyên sông/nhà.
 */
object HcmcRoadNetwork {
    val nodes: Map<String, RoadNode> by lazy {
        rawNodes.associateBy { it.id }
    }

    val edges: List<RoadEdge> by lazy {
        rawLinks.flatMap { (a, b) ->
            val nodeA = nodes.getValue(a)
            val nodeB = nodes.getValue(b)
            val dist = DistanceCalculator.haversineMeters(nodeA.location, nodeB.location).coerceAtLeast(1)
            listOf(
                RoadEdge(fromId = a, toId = b, distanceMeters = dist),
                RoadEdge(fromId = b, toId = a, distanceMeters = dist),
            )
        }
    }

    val adjacency: Map<String, List<RoadEdge>> by lazy {
        edges.groupBy { it.fromId }
    }

    private val rawNodes =
        listOf(
            // ===== Trung tâm Quận 1 =====
            RoadNode("q1_notre_dame", GeoPoint(10.7798, 106.6990)),
            RoadNode("q1_leduan_hbt", GeoPoint(10.7785, 106.7016)),
            RoadNode("q1_leduan_mac_dinh_chi", GeoPoint(10.7796, 106.7038)),
            RoadNode("q1_diamond", GeoPoint(10.7769, 106.7045)),
            RoadNode("q1_leduan_tdt", GeoPoint(10.7852, 106.7068)),
            RoadNode("q1_hbt_ltt", GeoPoint(10.7779, 106.7024)),
            RoadNode("q1_dongkhoi_ltt", GeoPoint(10.7769, 106.7034)),
            RoadNode("q1_nguyenhue_ltt", GeoPoint(10.7758, 106.7019)),
            RoadNode("q1_nguyenhue_branch", GeoPoint(10.7759, 106.7055)),
            RoadNode("q1_nguyenhue_leloi", GeoPoint(10.7736, 106.7036)),
            RoadNode("q1_dongkhoi_leloi", GeoPoint(10.7745, 106.7046)),
            RoadNode("q1_leloi_branch", GeoPoint(10.7725, 106.7040)),
            RoadNode("q1_leloi_pasteur", GeoPoint(10.7731, 106.7009)),
            RoadNode("q1_benthanh", GeoPoint(10.7720, 106.6980)),
            RoadNode("q1_thd_benthanh", GeoPoint(10.7720, 106.6989)),
            RoadNode("q1_bitexco", GeoPoint(10.7725, 106.7030)),
            RoadNode("q1_hamnghi_tdt", GeoPoint(10.7707, 106.7056)),
            RoadNode("q1_hamnghi_pasteur", GeoPoint(10.7710, 106.7015)),
            RoadNode("q1_tdt_melinh", GeoPoint(10.7762, 106.7063)),
            RoadNode("q1_thd_nth", GeoPoint(10.7689, 106.6952)),
            RoadNode("q1_vvk_calmette", GeoPoint(10.7686, 106.7012)),
            RoadNode("q1_calmette_north", GeoPoint(10.7679, 106.7014)),
            RoadNode("q1_khanhhoi_north", GeoPoint(10.7695, 106.7067)),
            // ===== Quận 3 & Trục Điện Biên Phủ / CMT8 =====
            RoadNode("q3_nkkd_dbp", GeoPoint(10.7828, 106.6928)),
            RoadNode("q1_hbt_dbp", GeoPoint(10.7882, 106.6952)),
            RoadNode("q3_cmt8_ntmk", GeoPoint(10.7738, 106.6905)),
            RoadNode("q3_cmt8_dbp", GeoPoint(10.7792, 106.6851)),
            RoadNode("q3_danchu", GeoPoint(10.7775, 106.6809)),
            // ===== Cầu & Bình Thạnh =====
            RoadNode("q1_thinghe_south", GeoPoint(10.7897, 106.7054)),
            RoadNode("bt_thinghe_north", GeoPoint(10.7914, 106.7067)),
            RoadNode("q1_nhc_tdt", GeoPoint(10.7825, 106.7082)),
            RoadNode("q1_bason_west", GeoPoint(10.7782, 106.7072)),
            RoadNode("td_bason_east", GeoPoint(10.7765, 106.7160)),
            RoadNode("bt_nhc_ntt", GeoPoint(10.7903, 106.7138)),
            RoadNode("bt_landmark", GeoPoint(10.7945, 106.7220)),
            RoadNode("bt_xvnt_ncv", GeoPoint(10.7947, 106.7095)),
            RoadNode("bt_xvnt_branch", GeoPoint(10.7957, 106.7105)),
            RoadNode("bt_hangxanh", GeoPoint(10.8010, 106.7113)),
            RoadNode("bt_dbp_tancang", GeoPoint(10.7990, 106.7210)),
            RoadNode("bt_saigon_west", GeoPoint(10.7988, 106.7235)),
            RoadNode("bt_binhtrieu_south", GeoPoint(10.8180, 106.7118)),
            RoadNode("bt_binhloi_west", GeoPoint(10.8260, 106.7120)),
            // ===== Thủ Đức & Thảo Điền =====
            RoadNode("td_saigon_east", GeoPoint(10.7996, 106.7285)),
            RoadNode("td_xlhn_thaodien", GeoPoint(10.8007, 106.7315)),
            RoadNode("td_thaodien_xuanthuy", GeoPoint(10.8035, 106.7322)),
            RoadNode("td_quochuong", GeoPoint(10.8032, 106.7292)),
            RoadNode("td_xlhn_anphu", GeoPoint(10.8045, 106.7525)),
            RoadNode("td_thuthien_loop", GeoPoint(10.7838, 106.7290)),
            RoadNode("td_ngatu_thuduc", GeoPoint(10.8492, 106.7745)),
            RoadNode("td_vovanngan", GeoPoint(10.8498, 106.7665)),
            RoadNode("td_branch", GeoPoint(10.8500, 106.7700)),
            RoadNode("td_khavancan_pvd", GeoPoint(10.8412, 106.7555)),
            // ===== Quận 4 & Quận 7 =====
            RoadNode("q4_calmette_south", GeoPoint(10.7646, 106.7017)),
            RoadNode("q4_khanhhoi_south", GeoPoint(10.7666, 106.7067)),
            RoadNode("q4_hoangdieu_kh", GeoPoint(10.7635, 106.7027)),
            RoadNode("q4_ntt_tanthuan", GeoPoint(10.7520, 106.7155)),
            RoadNode("q4_kenhte_north", GeoPoint(10.7528, 106.6995)),
            RoadNode("q7_kenhte_south", GeoPoint(10.7458, 106.7002)),
            RoadNode("q7_nht_ntt", GeoPoint(10.7418, 106.7008)),
            RoadNode("q7_ntt_lvb", GeoPoint(10.7375, 106.7145)),
            RoadNode("q7_branch", GeoPoint(10.7320, 106.7200)),
            RoadNode("q7_htp_txs", GeoPoint(10.7468, 106.7245)),
            // ===== Quận 10, Tân Bình, Tân Phú =====
            RoadNode("q10_3t2_lhp", GeoPoint(10.7712, 106.6752)),
            RoadNode("q10_3t2_ltk", GeoPoint(10.7668, 106.6598)),
            RoadNode("q10_ltk_tht", GeoPoint(10.7745, 106.6562)),
            RoadNode("tb_ltk_llq", GeoPoint(10.7852, 106.6525)),
            RoadNode("tb_langchaca", GeoPoint(10.7998, 106.6625)),
            RoadNode("tb_conghoa_tc", GeoPoint(10.8058, 106.6358)),
            RoadNode("tp_tc_auco", GeoPoint(10.7995, 106.6378)),
            RoadNode("tp_auco_branch", GeoPoint(10.7980, 106.6300)),
            RoadNode("tp_auco_lbb", GeoPoint(10.7955, 106.6305)),
            RoadNode("tp_lbb_hb", GeoPoint(10.7752, 106.6338)),
            RoadNode("q11_3t2_hb", GeoPoint(10.7652, 106.6425)),
        )

    private val rawLinks =
        listOf(
            // Quận 1 core grid
            "q1_notre_dame" to "q1_leduan_hbt",
            "q1_notre_dame" to "q1_leloi_pasteur",
            "q1_notre_dame" to "q3_nkkd_dbp",
            "q1_leduan_hbt" to "q1_leduan_mac_dinh_chi",
            "q1_leduan_hbt" to "q1_hbt_ltt",
            "q1_leduan_mac_dinh_chi" to "q1_diamond",
            "q1_leduan_mac_dinh_chi" to "q1_leduan_tdt",
            "q1_diamond" to "q1_dongkhoi_ltt",
            "q1_diamond" to "q1_nguyenhue_branch",
            "q1_leduan_tdt" to "q1_thinghe_south",
            "q1_leduan_tdt" to "q1_nhc_tdt",
            "q1_hbt_ltt" to "q1_dongkhoi_ltt",
            "q1_hbt_ltt" to "q1_nguyenhue_ltt",
            "q1_hbt_ltt" to "q1_hbt_dbp",
            "q1_dongkhoi_ltt" to "q1_nguyenhue_ltt",
            "q1_dongkhoi_ltt" to "q1_dongkhoi_leloi",
            "q1_dongkhoi_ltt" to "q1_nguyenhue_branch",
            "q1_nguyenhue_branch" to "q1_tdt_melinh",
            "q1_nguyenhue_ltt" to "q1_nguyenhue_leloi",
            "q1_nguyenhue_leloi" to "q1_dongkhoi_leloi",
            "q1_nguyenhue_leloi" to "q1_leloi_pasteur",
            "q1_nguyenhue_leloi" to "q1_leloi_branch",
            "q1_dongkhoi_leloi" to "q1_leloi_branch",
            "q1_dongkhoi_leloi" to "q1_tdt_melinh",
            "q1_leloi_branch" to "q1_bitexco",
            "q1_leloi_pasteur" to "q1_benthanh",
            "q1_leloi_pasteur" to "q1_hamnghi_pasteur",
            "q1_benthanh" to "q1_thd_benthanh",
            "q1_benthanh" to "q3_cmt8_ntmk",
            "q1_thd_benthanh" to "q1_thd_nth",
            "q1_thd_benthanh" to "q1_hamnghi_pasteur",
            "q1_bitexco" to "q1_hamnghi_pasteur",
            "q1_bitexco" to "q1_hamnghi_tdt",
            "q1_hamnghi_tdt" to "q1_tdt_melinh",
            "q1_hamnghi_tdt" to "q1_khanhhoi_north",
            "q1_hamnghi_pasteur" to "q1_vvk_calmette",
            "q1_vvk_calmette" to "q1_calmette_north",
            "q1_vvk_calmette" to "q1_thd_nth",
            "q1_vvk_calmette" to "q1_khanhhoi_north",
            "q1_tdt_melinh" to "q1_bason_west",
            "q1_bason_west" to "q1_nhc_tdt",
            "q1_bason_west" to "td_bason_east",
            // Quận 3 & trục hướng Tây
            "q1_notre_dame" to "q3_cmt8_ntmk",
            "q3_nkkd_dbp" to "q1_hbt_dbp",
            "q3_nkkd_dbp" to "q3_cmt8_dbp",
            "q1_hbt_dbp" to "q1_thinghe_south",
            "q3_cmt8_ntmk" to "q3_cmt8_dbp",
            "q3_cmt8_ntmk" to "q10_3t2_lhp",
            "q3_cmt8_dbp" to "q3_danchu",
            "q3_danchu" to "q10_3t2_lhp",
            "q3_danchu" to "tb_langchaca",
            // Bình Thạnh & Cầu Sài Gòn & Thảo Điền & Thủ Đức
            "q1_thinghe_south" to "bt_thinghe_north",
            "bt_thinghe_north" to "bt_xvnt_ncv",
            "q1_nhc_tdt" to "bt_nhc_ntt",
            "bt_nhc_ntt" to "bt_xvnt_ncv",
            "bt_nhc_ntt" to "bt_landmark",
            "bt_landmark" to "bt_dbp_tancang",
            "bt_xvnt_ncv" to "bt_xvnt_branch",
            "bt_xvnt_branch" to "bt_hangxanh",
            "bt_hangxanh" to "bt_dbp_tancang",
            "bt_hangxanh" to "bt_binhtrieu_south",
            "bt_dbp_tancang" to "bt_saigon_west",
            "bt_saigon_west" to "td_saigon_east",
            "td_bason_east" to "td_thuthien_loop",
            "td_thuthien_loop" to "td_saigon_east",
            "td_saigon_east" to "td_xlhn_thaodien",
            "td_xlhn_thaodien" to "td_thaodien_xuanthuy",
            "td_thaodien_xuanthuy" to "td_quochuong",
            "td_xlhn_thaodien" to "td_xlhn_anphu",
            "td_xlhn_anphu" to "td_ngatu_thuduc",
            "bt_binhtrieu_south" to "bt_binhloi_west",
            "bt_binhloi_west" to "td_khavancan_pvd",
            "td_khavancan_pvd" to "td_vovanngan",
            "td_vovanngan" to "td_branch",
            "td_branch" to "td_ngatu_thuduc",
            // Quận 4 & Quận 7
            "q1_calmette_north" to "q4_calmette_south",
            "q1_khanhhoi_north" to "q4_khanhhoi_south",
            "q4_calmette_south" to "q4_hoangdieu_kh",
            "q4_khanhhoi_south" to "q4_hoangdieu_kh",
            "q4_khanhhoi_south" to "q4_ntt_tanthuan",
            "q4_hoangdieu_kh" to "q4_kenhte_north",
            "q4_kenhte_north" to "q7_kenhte_south",
            "q7_kenhte_south" to "q7_nht_ntt",
            "q7_nht_ntt" to "q7_ntt_lvb",
            "q7_ntt_lvb" to "q7_branch",
            "q4_ntt_tanthuan" to "q7_htp_txs",
            "q7_htp_txs" to "q7_branch",
            // Quận 10, Tân Bình, Tân Phú
            "q10_3t2_lhp" to "q10_3t2_ltk",
            "q10_3t2_ltk" to "q10_ltk_tht",
            "q10_3t2_ltk" to "q11_3t2_hb",
            "q10_ltk_tht" to "tb_ltk_llq",
            "tb_ltk_llq" to "tb_langchaca",
            "tb_ltk_llq" to "tp_auco_lbb",
            "tb_langchaca" to "tb_conghoa_tc",
            "tb_conghoa_tc" to "tp_tc_auco",
            "tp_tc_auco" to "tp_auco_branch",
            "tp_auco_branch" to "tp_auco_lbb",
            "tp_auco_lbb" to "tp_lbb_hb",
            "tp_lbb_hb" to "q11_3t2_hb",
        )
}
