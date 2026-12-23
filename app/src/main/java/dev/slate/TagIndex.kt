package dev.slate

// Site identifiers mirror JableTVList.SIDEBAR_TAGS in UAV-Downloader (8d3fdda8).
val tagGroups=linkedMapOf(
    "服装" to linkedMapOf(
        "black-pantyhose" to "黑丝",
        "knee-socks" to "过膝袜",
        "sportswear" to "运动装",
        "flesh-toned-pantyhose" to "肉丝",
        "pantyhose" to "丝袜",
        "glasses" to "眼镜娘",
        "kemonomimi" to "兽耳",
        "fishnets" to "渔网",
        "swimsuit" to "泳装",
        "school-uniform" to "校服",
        "cheongsam" to "旗袍",
        "wedding-dress" to "婚纱",
        "maid" to "女仆",
        "kimono" to "和服",
        "stockings" to "吊带袜",
        "bunny-girl" to "兔女郎",
        "Cosplay" to "Cosplay"
    ),
    "身材" to linkedMapOf(
        "suntan" to "黑肉",
        "tall" to "长身",
        "flexible-body" to "软体",
        "small-tits" to "贫乳",
        "beautiful-leg" to "美腿",
        "beautiful-butt" to "美尻",
        "tattoo" to "纹身",
        "short-hair" to "短发",
        "hairless-pussy" to "白虎",
        "mature-woman" to "熟女",
        "big-tits" to "巨乳",
        "girl" to "少女",
        "dainty" to "娇小"
    ),
    "交合" to linkedMapOf(
        "facial" to "颜射",
        "footjob" to "脚交",
        "anal-sex" to "肛交",
        "spasms" to "痉挛",
        "squirting" to "潮吹",
        "deep-throat" to "深喉",
        "kiss" to "接吻",
        "cum-in-mouth" to "口爆",
        "blowjob" to "口交",
        "tit-wank" to "乳交",
        "creampie" to "中出"
    ),
    "玩法" to linkedMapOf(
        "outdoor" to "露出",
        "gang-intrusion" to "集团进犯",
        "intrusion" to "进犯",
        "tune" to "调教",
        "bondage" to "捆绑",
        "quickie" to "瞬间插入",
        "chikan" to "痴汉",
        "chizyo" to "痴女",
        "masochism-guy" to "男M",
        "crapulence" to "泥醉",
        "soapland" to "泡姬",
        "breast-milk" to "母乳",
        "piss" to "放尿",
        "massage" to "按摩",
        "groupsex" to "多P",
        "grip" to "刑具",
        "insult" to "凌辱",
        "10-times-a-day" to "一日十回",
        "3p" to "3P"
    ),
    "剧情" to linkedMapOf(
        "black" to "黑人",
        "ugly-man" to "丑男",
        "temptation" to "诱惑",
        "kinship" to "亲属",
        "virginity" to "童贞",
        "time-stop" to "时间停止",
        "avenge" to "复仇",
        "age-difference" to "年龄差",
        "giant" to "巨汉",
        "love-potion" to "媚药",
        "sex-beside-husband" to "夫目前犯",
        "affair" to "出轨",
        "hypnosis" to "催眠",
        "private-cam" to "偷拍",
        "rainy-day" to "下雨天",
        "ntr" to "NTR"
    ),
    "角色" to linkedMapOf(
        "club-hostess-and-sex-worker" to "风俗娘",
        "doctor" to "医生",
        "fugitive" to "逃犯",
        "nurse" to "护士",
        "teacher" to "老师",
        "flight-attendant" to "空姐",
        "team-manager" to "球队经理",
        "widow" to "未亡人",
        "detective" to "搜查官",
        "couple" to "情侣",
        "housewife" to "家政妇",
        "private-teacher" to "家庭教师",
        "idol" to "偶像",
        "wife" to "人妻",
        "female-anchor" to "主播",
        "ol" to "OL"
    ),
    "地点" to linkedMapOf(
        "magic-mirror" to "魔镜号",
        "tram" to "电车",
        "first-night" to "处女",
        "prison" to "监狱",
        "hot-spring" to "温泉",
        "bathing-place" to "洗浴场",
        "swimming-pool" to "泳池",
        "car" to "汽车",
        "toilet" to "厕所",
        "school" to "学校",
        "library" to "图书馆",
        "gym-room" to "健身房",
        "store" to "便利店"
    ),
    "杂项" to linkedMapOf(
        "video-recording" to "录像",
        "debut-retires" to "处女作/引退作",
        "variety-show" to "综艺",
        "festival" to "节日主题",
        "thanksgiving" to "感谢祭",
        "more-than-4-hours" to "4小时以上"
    )
)
val tagNames=tagGroups.values.flatMap { it.toList() }.toMap()
val initialTag=tagNames.keys.first()
fun groupForTag(id:String)=tagGroups.entries.first { id in it.value }.key

fun matchingTags(term:String):Map<String,Map<String,String>>{
    val q=term.trim()
    if(q.isEmpty())return tagGroups
    return tagGroups.mapValues{(name,items)->
        items.filter{(id,label)->name.contains(q) || label.contains(q,true) || id.contains(q,true)}
    }.filterValues{it.isNotEmpty()}
}


fun visibleTags(group:String,query:String):List<Pair<String,String>> =
    if(query.isBlank())tagGroups.getValue(group).toList()
    else matchingTags(query).values.flatMap {it.toList()}
