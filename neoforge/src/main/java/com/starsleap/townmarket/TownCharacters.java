package com.starsleap.townmarket;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.List;

final class TownCharacters {
    record Topic(String question, String reply) {}
    record Character(String greeting, Topic work, Topic past) {}

    private static final String POPULATION = "townmarket910_population_";
    private static final String FAMILY = "townmarket910_family_";
    private static final List<Character> NEIGHBORS = List.of(
            person("我给街坊补屋顶。进来说，别站屋檐滴水的地方。", "哪一片屋顶最难修？", "樱花巷最难，瓦片得从里面递。小孩在楼下数我掉了几回锤子。", "你为什么留下？", "从前我沿路找木工活。头一年收工，邻居把我挂在露天的木料一块块搬进了自家棚子。"),
            person("别动那筐叶子，等我先挑完不卷边的。", "这些叶子有用吗？", "最完整的夹进账本吸潮，卷边的给园丁做堆肥。下雨天连枯叶都有两处买家。", "你在哪儿收叶？", "地球树广场早上归扫街的，我总等她扫完再去，省得她扫第二回。"),
            person("我替邻居送信。名字慢慢说，我只记一次。", "哪里的信最难送？", "城外农舍有人换班后才回家。我把信交给那家守夜的人，省得叫醒刚收工的农夫。", "有送不出的信吗？", "有封信写着‘过桥第二盏灯’。那年桥修宽了，多了一排灯，我追着面包车才找着收信的人。"),
            person("我给各家量布。进来坐吧，凳上的线是留给衣袖的。", "守卫的披风是谁缝的？", "守卫自己缝坏的，我再拆开重来。弓卫老把扣子钉到拉弦那一边，我返工过三次。", "你最舍不得卖哪匹布？", "第一卷蓝布。住进来那年邻居替我染过两遍，还是没染成旗上的颜色，我却一直留着。"),
            person("你从哪条路来的？我在等赶车人顺路还桶。", "你每天替谁挑水？", "先去面包坊，再去旅店。下午我给工坊捎水，赫尔曼会帮我把松动的桶箍敲紧。", "城里什么时候最安静？", "第一车面包出炉前。我在井边能听见城墙换岗，也能听见酒馆后门的猫叫。"),
            person("我替商队记车轮。慢一点说，货和人我分两本记。", "为什么分开记？", "货迟到有价钱可算，人迟到就得有人去找。我每晚先对人那本。", "你记得第一支车队吗？", "三辆车只有一辆跑完全程，另外两辆留在外田。满车的人没有怪田主，第二天合力把路垫平了。"),
            person("我正削勺子。锉刀声有点响，坐近些再问。", "哪家订的勺子最多？", "旅店。它每次叫我做同样长，我偏让每把柄尾有一点差别，失散了才好认。", "最难下刀的是哪块木料？", "广场修座椅剩的一小截樱木。枝疤留在勺柄上，拿久了才显得顺手。"),
            person("先喝口水。我的陶壶会漏，所以总倒得很快。", "你在做什么陶器？", "给登记站做杯子。南站爱高的，北站怕风吹倒，只要矮的。", "这把旧壶为什么还留着？", "女儿第一次烧出来的。市政厅办落成那天，它给整条街倒过水。")
    );

    private static final List<Topic> PERSONAL = List.of(
            new Topic("你常把什么带在身上？", "一把小钥匙。那间老屋拆掉后门锁就没了，拿着它却总让我想起以前的邻居。"),
            new Topic("收工后你爱去哪里？", "我爱在花园长凳上听雨落到叶子上，雨一大就躲到樱花巷的屋檐下面。"),
            new Topic("镇上谁最懂你？", "面包师。我每天最后一个去，她知道我想留一个没那么脆的面包给家里人。"),
            new Topic("哪一条镇规最合你意？", "夜里给过路人留一盏灯。我初来时就是靠最后那盏灯找到旅店的。"),
            new Topic("你最盼哪一天？", "等赶集的人都回家，我想跟隔壁的孩子在空广场用粉笔画一条比大路还宽的河。"),
            new Topic("你习惯什么时候起床？", "北门开门前。早些去集市，远处只听得到空车轮，回来时就全是讨价还价的声音了。"),
            new Topic("有不愿丢掉的旧东西吗？", "有一张画反了的镇子地图。我一直留给新来的孩子找错，找齐的时候他们也认得回家的路了。"),
            new Topic("会想搬到城外住吗？", "想过。可去城外住了三天，我倒先想念隔壁那扇总关不紧的门。"),
            new Topic("这里哪处的景色最好？", "东交易所刚开门的时候。太阳从门缝照进去，连地板上的灰都飘得很慢。"),
            new Topic("你跟邻居最常争什么？", "谁去换街角那盏灯。隔壁嫌我够不到，我嫌他连梯子都立不稳。")
    );

    private static final List<Topic> GUARD_OFF_DUTY = List.of(
            new Topic("你为什么总戴着旧手套？", "头一任队长退下来时留给我的。他只叮嘱一件事，夜里帮人捡东西前先把灯提稳。"),
            new Topic("交班以后你去哪儿？", "我学着替面包师揉面。上次握得太紧，她叫我先把手当成两张木勺。"),
            new Topic("你怎样让自己记牢路线？", "每到一个转弯我就记一扇门。路灯坏了也能摸着门环走回岗。"),
            new Topic("夜里有什么声音让你安心？", "东街的织布梭子。那家人熄灯比我交班都晚，路过时我总站在檐边听一会儿。"),
            new Topic("值夜有怕过的时候吗？", "有。每次接班我都先跟前一班对一遍街上的事。知道哪里还有人，走起来心里就稳了。"),
            new Topic("你腰上怎么拴了两把铃？", "重的喊来巡逻队，轻的叫醒我家门口睡觉的狗。上回拴反了，半条街都醒了。"),
            new Topic("你最想换到哪一岗？", "去城门。新来的总问同一件事：走多远能进广场？有人问，我就知道这条路有人等。"),
            new Topic("下雨的时候站岗要做什么准备？", "多一块干布，给新人擦武器。雨下久了，我会替个子矮的那位先赶到檐下看看。"),
            new Topic("哪位街坊会记得你的名字？", "守花园的那家孩子。他总把名字叫反，喊完还站在那里等我纠正他。"),
            new Topic("你觉得哪段路最考验人？", "从一盏灯走到下一盏灯，路面看着简单。住户临时搬出一只箱子，队形就要由我改。")
    );

    private static final String[] GUARD_SURNAMES = {"乔", "程", "顾", "兰", "陶", "闻", "萧", "梁", "霍", "许", "鲁", "林"};
    private static final String[] GUARD_GIVEN_NAMES = {"巡", "霜", "鸣", "衡", "岳", "风", "青", "翎", "照", "岚", "正", "远", "宁", "星", "松", "行"};

    private TownCharacters() {}

    static Character resident(Entity entity, String role) {
        if (entity instanceof Villager villager) {
            String profession = villager.getVillagerData().profession().unwrapKey()
                    .map(key -> key.identifier().getPath()).orElse("none");
            return merchant(profession);
        }
        return switch (role) {
            case "blacksmith" -> person("把刀背朝我，锋朝外。说吧，哪儿不顺手？", "为什么留着北门旧灯的铜环？", "灯罩碎了还好换。那只铜环是老工匠敲的，底下有他留下的记号，敲平才叫浪费。", "谁教你听铁的声音？", "我师父只让我拉风箱。有回炉子里一声脆响，他头也不抬就叫我退半步。我学了三年才听出差别。");
            case "innkeeper" -> person("找位置坐就行。我先听你想吃什么，再听你从哪儿来。", "旅店的炉子为什么总亮？", "末班巡逻回来得晚，锅里总得给他们留一点。阿玖有回也来讨，我照样先给刚交班的人盛。", "谁把灯的碎片送来的？", "车夫怕登记误时，把碎片连布一起塞给我。我还得追出去，把他落下的水壶也还了。");
            case "quartermaster" -> person("报箱数，别报估计。我们这里差一箱就得重数。", "为什么清单上总留一栏？", "是给暴雨和断路准备的。没人能预先填好，只能先留出地方、准备够粮。", "仓库里什么最难管？", "借出的铲子永远比还回来的多。后来我找阿玖把借条做成双联，账才跟得上人。");
            case "priest" -> person("寒暄可以等。你要是累了，先让腿歇一会儿。", "你平时在这里做什么？", "我替人收拾不能带走的旧物。有人留只碗，有人留一双靴，我每件都记它原来放在哪儿。", "还记得第一次夜巡吗？", "我替受伤的人守了一夜。天亮才发现院门一直开着，邻居静静往屋里送了三次热水。");
            case "captain" -> person("我认得本队每个人的脚步。你的轻，进来慢慢说。", "为什么让弓卫上墙？", "墙上先看得见火光。近卫留在街口，弓卫找准方向，就能把人和怪物隔开。", "你怎么看阿玖？", "有一回他改过我的夜巡线，因为我只数了巷口，漏算了巷里那些还没有灯的人家。");
            case "steward" -> person("说地名吧。我不用图也能从这里给你数到那里的路口。", "镇里为什么这么重视路灯？", "城外田地由各家管，灯和路由镇里照看。雨夜里乡亲也得有办法把伤员送进城。", "哪一次修路最难协调？", "铺中央广场时，两家各想把台阶挪到隔壁。最后先给老人留了平路，他们才肯一起搬砖。");
            case "baker" -> person("慢走一步，刚出炉。你等我把这排面包翻个面。", "第一炉给谁？", "交班的弓手。第二炉才摆到架上。麦子潮的时候我得比他们早起一阵。", "哪种面包总卖不完？", "我试着加过海盐。渔夫说味道像在船舷上吃了一口风，后来成了他一个人的留货。");
            case "gardener" -> person("当心脚边的嫩芽。花开前它和草差不多，看错过的人可多了。", "为什么路在樱花树旁边拐弯？", "不能压住老树根。我把工匠叫过来摸了摸刚出土的根，他才肯把路往旁边让。", "你怎样记住谁种的花？", "我每年让住户自己留一小袋种子。来年认得种子，认不出是谁种的，我就挨门去问。");
            case "airship" -> person("先看风旗。船还没到，风总比它先到。", "船上的人靠什么辨方向？", "城门灯和屋顶。蓝旗一齐朝西的时候，舵手肯定会绕过北坡。", "你最久等过一趟船多久？", "三夜。我怕船认不出城，天天把梯下的灯往外挪半格，人却是在地面坐马车回来的。");
            case "gatekeeper" -> person("地上的泥可以往旁边蹭，记录上的泥得等我晾干再擦。", "为什么在边境先办登记？", "原本城门只够两车并行，排队时谁也出不了城。如今北、南两站先问来意，我核对登记就能放行。", "北门的旧灯照得够吗？", "够我记住以前守这扇门的人。新罩换了，我还把旧铜环装在原处。");
            case "clerk" -> person("等一等，墨没干。你先说要找哪年的事。", "登记簿从什么时候开始用？", "第一本是磨坊送来的旧账册。最末两页至今还有当年的麦价。", "你最难忘哪条记录？", "阿玖签的头一条修路令。原稿旁边画着他踩进泥坑的那只鞋，我把草稿也收进柜了。");
            case "guildmaster" -> person("委托按紧急程度排。镇长批下来的，我也一样一张张核对。", "公会谁来发委托？", "各家都能来。涉及镇库和城防的由阿玖签字，我核实送货路线、时间和报酬。", "你怎么认识阿玖的？", "修第一条石路的时候，我们为运费吵了整晚。天亮他把工钱补齐，叫我把收据贴到大家都看得见的地方。");
            case "fisher" -> person("先坐稳。岸上可没人替你喊浪过来了。", "进出港靠哪盏灯？", "从海上看，小灯塔和对面的哨塔留着入港口。雾里要肯慢一点，船才不会靠上城墙。", "有过空网回来的一天吗？", "风太大那次一条鱼都没捞着，网里却拖回来半块老码头木牌。它现在垫着我收网的脚凳。");
            case "bridgekeeper" -> person("先踏实地，再谈脚下的桥。我叫方栎。", "你怎么听出哪块板松了？",
                    "钉得好的板是闷声。脆响不算，吱一声才是真的没抱紧梁。", "为什么把坏木留在棚里？", "一块留给徒弟看，另一块垫案脚。坏了也不用全扔。" );
            case "lamplighter" -> person("别盯灯芯。看它离你脚边多远。我是闻星。", "灯不应该挂得越高越好吗？",
                    "城门要照车，住家要照路。灯举高一尺，窗里的孩子能晚睡半宿。", "腰上那根红绳是干什么的？", "每换完一盏就解一个结。手里拿着灯，不好翻册子。" );
            case "tavern_asleep" -> person("……酒杯不要……放桌边……", "他怎么睡着了？", "我只闭会儿眼……卸完夜车都天亮了，让我听完炉火再回去。", "你把什么攥在手里？", "送货签，朝东交易所去的……天亮了记得叫我，我还没把它交回去。");
            case "tavern_drinker" -> entity.getName().getString().contains("柳青")
                    ? person("坐这边，离门远。夜风一吹，我又要掀炉盖。", "南门夜里什么样？", "从马车上看，麦田的灯像一串散开的棋子。哪盏熄了我都能数出来。", "你这次来送什么？", "两卷防雨布。玛拉去年借我披风挡雨，我给她留了一卷，不收她的账。")
                    : person("我的酒先别续。我正等一辆最好别晚点的车。", "北门那张长凳是谁放的？", "我和守门的联手抬过去的。他说给等车人坐，结果自己歇脚时从来不坐。", "你为什么天天等车？", "妹妹跟公会跑外路。她回镇时一准先来还我马铃铛，我宁愿早点把位子占下。");
            default -> neighbor(entity);
        };
    }

    static boolean isWorkingVillager(Entity entity) {
        return entity instanceof Villager && entity.entityTags().stream().anyMatch(tag ->
                tag.startsWith(POPULATION + "stall_") || tag.startsWith(POPULATION + "farmer_")
                        || tag.startsWith(POPULATION + "garden_farmer_"));
    }

    private static Character merchant(String profession) {
        return switch (profession) {
            case "farmer" -> person("别踩田边。眼下土软，一脚下去水渠就偏了。", "你怎么挑留种的麦？", "先看哪一把最不怕风，打下来的种单独包。头一块地每年先拿它试。", "收成少了怎么办？", "把种粮留够，第二天去公会说实数。阿玖会从镇仓拨粮，不能等麦价涨了才开口。");
            case "fisherman" -> person("早上的鱼篓还在滴水。你想看鱼还是认潮？", "什么鱼适合留给旅店？", "渔网一提还乱跳的。旅店爱做当天的汤，盐都不用下多少。", "你遇到过大风吗？", "小灯塔被浪遮过一阵，倒是对岸旗先让我分清了风向。那天我把船绳多打了一扣。");
            case "shepherd" -> person("慢点靠近。羊认得我的鞋，还不认得你的。", "哪批羊毛适合做旗？", "春剪短毛薄，能吃得住蓝染。留长的去做冬披风，别跟春毛混了。", "最难赶的是哪只羊？", "头羊小时候在樱花树下摔过，长大后宁愿绕大半圈，也不肯从树影里走。");
            case "butcher" -> person("看哪一块跟我指，我来下刀。案板洗好没多久。", "每天都拿同一批货吗？", "先问牛舍谁值早班，再决定订多少。赶上集日我会给饭馆留些小份。", "为什么案板角上有个缺口？", "从老摊子搬过来的。淹水那次它卡在石缝里，是仓库的人把它捞出来的。");
            case "cartographer" -> person("借过，图还没晾干。你的来路说得越细越好。", "为什么画了两套环线？", "墙内按功能分区，墙外按离城的距离分区。我画同样的灯标，夜里两个地方的灯都归城里管。", "地图最常画错哪里？", "桥南。我把汛期的浅滩画成过陆地，才知道车轮陷住和脚陷住是两回事。");
            case "mason" -> person("我说得快，手上这把凿子慢。你先问。", "为什么坡上铺半砖？", "推车的人在高处不好掉头。半砖接着整石，让人一直能走到门口。", "你刻过 910 牌头吗？", "先按三个石格分墨线，再刻边。只看其中一格谁也认不出字，拼完才是城名。");
            case "fletcher" -> person("挑箭先看杆直不直。羽毛好看，飞歪了也白搭。", "城墙上用什么箭？", "收齐同批木杆再试射。不同干湿的箭飞起来不一样，换班的人可不能替我猜。", "第一次给城防交货顺利吗？", "箭箱淋湿了。我把能用的分给近门两位弓手，当晚借军营的火把剩下的全烘了一遍。");
            case "leatherworker" -> person("手干的话可以摸摸这张皮，边角别硬折。", "巡逻腰带最容易坏哪儿？", "水壶扣边。天天绕城的人手劲大，我现在多缝一道。", "这口针盒哪来的？", "是南边登记站收下的一只旧木杯。杯柄断了，做成针盒刚好拿得稳。");
            case "toolsmith" -> person("把工具放台面中央。我看看是口坏了，还是柄松了。", "哪样工具最难补货？", "木柄。工坊的铁有账可查，木料还得看晒没晒透。", "你会把旧柄留下吗？", "左手的刨子都留着。有人习惯了某一把，宁可来修五次也不肯换。");
            default -> person("嘘，墨在这边晾着。要问地方我能给你画图。", "最受欢迎的是哪本书？", "城镇手册外面包了硬皮，守卫和送货人常借。哪页最脏我就知道哪张图该重画。", "城镇最早记下的故事是什么？", "那时候只有一盏灯和几把秤。阿玖说要先保证每个人夜里看得见回家的路，然后才谈扩建。");
        };
    }

    private static Character neighbor(Entity entity) {
        int seed = index(entity);
        if (entity instanceof TownResident resident) {
            if (TownResident.isChildVariant(resident.variant())) {
                return person("我马上就得回去。你能在响钟前问完吗？", "你在哪里跟朋友玩？", "我们在广场找同样的旗，找到三面才回去。前天有一个人把面包坊门口的蓝布也算进去了。", "你想去哪儿看看？", "想去哨塔借一会儿望风的位置。我跟姐姐说我能看见家，她说我连屋顶都认错过。");
            }
            if (TownResident.isElderVariant(resident.variant())) {
                return person("我这凳子空着一半，坐下再说。", "以前的菜市场在哪里？", "磨坊旁边。谁带多的东西就在地上铺一张布，阿玖那会儿帮人修秤。", "现在最舍不得哪里？", "还留着当年石槽的那条街。换了好多回砖，老雨水沟却还没改方向。");
            }
        }
        if (hasPost(entity, "market_visitor_")) {
            return person("我只买清单上那几样。你要问什么？", "你从哪个门来赶集？", seed % 2 == 0 ? "北门，我总先把种子交给公会，再来摊位上挑盐。" : "南门，我想趁摊主出来摆蓝布以前买完面粉。", "你为什么常来？", "街坊总说顺手帮我捎。我还是愿意自己走一趟，路上总能听到跟上次不一样的事。");
        }
        return NEIGHBORS.get(seed % NEIGHBORS.size());
    }

    static String familiar(Entity entity, String role) {
        return switch (role) {
            case "innkeeper" -> "还是原来的座位？炉边的位置我给你留着。";
            case "blacksmith" -> "你记得炉前那条线。往里一步，我找张凳子。";
            case "guildmaster" -> "你要看哪张委托？我把给熟人的副本单独留了一份。";
            case "gatekeeper" -> "认得你。先站到灯下，别挡着进门的车。";
            case "baker" -> "你来得正好，靠门的是今天新烤的。";
            case "gardener" -> "看这边，上回跟你说的那株已经开了。";
            case "bridgekeeper" -> "听脚下，不用听我。你已经会分哪种声响不对了。";
            case "lamplighter" -> "今天没刮风。你可以等到天暗，亲自估一估灯照到哪。";
            default -> index(entity) % 2 == 0 ? "我认得你，等我把手上的活放一放。" : "你又来了。靠近些说，街上有点吵。";
        };
    }

    static Topic personal(Entity entity, String role) {
        return switch (role) {
            case "innkeeper" -> new Topic("北门熄灯那晚，旅店做了什么？", "伊森托人报信时，面包师刚送来一炉。我留车夫在火边吃东西，把铜环交给铁匠认印记。");
            case "blacksmith" -> new Topic("旧灯修好以后，谁把它挂回去？", "伊森说要等最后一辆车。他徒手扶着灯，我只好让面包师借块干布，免得铜环烫手。");
            case "gatekeeper" -> new Topic("那晚关北门是谁的主意？", "我先让人去旅店报信，南境的秦禾腾出了转车的地方。阿玖后来把这条绕行路写进每班的交接簿。");
            case "baker" -> new Topic("北门熄灯时，为何多烤一炉？", "玛拉说有车夫困在旅店，铁匠那边也还有人没吃饭。我把面包分成两筐，托巡夜的人各带一筐。");
            case "quartermaster" -> new Topic("那次换灯怎么会改仓库的账？", "玛拉把旅店的油先给了北门。第二天我开了第一张照明补给单，谁借出公共用度都能凭票领回去。");
            case "guildmaster" -> new Topic("公会如何处理北门熄灯漏掉的货？", "白砚对车牌，秦禾指路，我按回执给车夫补了脚钱。跟镇长磨了一早上，以后夜路的额外补贴就写进委托了。");
            case "steward" -> new Topic("北门修灯以后，谁照看田里的灯？", "阿玖让我也巡田边。我带人走了一圈，灯坏了往镇里报，每个村口如今都有人知道该找谁。");
            case "bridgekeeper" -> new Topic("桥板上那道刻痕是什么？", "我父亲留下的记号。他不爱在牌上署名，只记木料朝水的那一面。" );
            case "lamplighter" -> new Topic("你总把最暗的那盏留到最后？", "小时候我住在街尾。每换一盏灯，都觉得回家路又变长了。现在我从街尾往回点。" );
            default -> PERSONAL.get(index(entity) / NEIGHBORS.size() % PERSONAL.size());
        };
    }

    static Character guard(MarketGuard guard) {
        if (hasPost(guard, "wall_archer_") || guard.role().equals("城墙巡逻")) {
            return person("别探过垛口。要看远处，我给你指出来。", "墙上先看哪里？", "先看两盏灯中间的黑处，再看城墙脚下。靠墙的人走进那段阴影前，我就该看见他。", "你第一次在墙上值夜时怕吗？", "我把风吹旗子的声音听成了脚步。老弓手叫我摸墙上的三道刀痕，到天亮我数它比数怪还熟。");
        }
        if (guard.role().endsWith(MarketGuard.CAPTAIN_SUFFIX)) {
            return person("靠近一点。问完我得去点人。", "小队怎么分工？", "两名近卫照看街口，两名弓卫拉开视线。我走最后，确认该回来的都回来了。", "你带队最怕什么？", "怕大家只跟着我看一个方向。第一回巡逻我就漏了背后的巷口，是跑得最慢的人发现的。");
        }
        if (hasPost(guard, "civic_guard_")) {
            return person("要见镇长就沿正门走。门边得给办事的人留出地方。", "市政厅最忙的时候是哪会儿？", "开市前。两边交易所催清单，阿玖多半先签镇里今天要修的灯和路。", "最难守的一班是什么时候？", "门外有人因雨困了一整天。我怕他挡住门，把两块垫脚石挪到有檐的地方，后来每天都有人坐那里等。");
        }
        if (guard.holdsGuardBow()) {
            return person("听声找人也管用。不过现在看见你了，说吧。", "弓卫怎么认自己的防区？", "灯下归街面的近卫，巷尾和屋檐交给我们。碰见赶路的人先等他过去。", "你有过射不中的时候吗？", "头一回上岗，雨把弦浸松了。后来面包坊留了个干架，我上哨前总要在那里换弦。");
        }
        return person("你沿路走就是。我盯的是灯照不到的地方。", "你们平时巡哪儿？", "看过街口还要看门后。哪户人家今天搬货，哪块地砖翘了，都得记下来交班。", "守过最热闹的一夜是什么时候？", "头一回夜集。我护着最后一辆车从人群里出去，车夫下次来还记得要给自己留半条路。");
    }

    static Topic offDuty(MarketGuard guard) {
        return GUARD_OFF_DUTY.get(index(guard) / GUARD_GIVEN_NAMES.length % GUARD_OFF_DUTY.size());
    }

    static boolean northRegistrar(MarketGuard guard) {
        return hasPost(guard, "checkpoint_north_") || hasPost(guard, "registrar_north") || hasPost(guard, "gate_registrar_north");
    }

    static String guardName(MarketGuard guard) {
        if (MarketGuard.GATE_REGISTRAR.equals(guard.role())) return northRegistrar(guard) ? "北门门卫 · 白砚" : "南门门卫 · 秦禾";
        if (guard.isRegistrar()) return northRegistrar(guard) ? "北境登记官 · 白砚" : "南境登记官 · 秦禾";
        int seed = index(guard);
        String surname = GUARD_SURNAMES[seed % GUARD_SURNAMES.length];
        String given = GUARD_GIVEN_NAMES[seed / GUARD_SURNAMES.length % GUARD_GIVEN_NAMES.length];
        return surname + given + " · " + guard.role();
    }

    private static Character person(String greeting, String workQuestion, String workReply, String pastQuestion, String pastReply) {
        return new Character(greeting, new Topic(workQuestion, workReply), new Topic(pastQuestion, pastReply));
    }

    private static boolean hasPost(Entity entity, String name) {
        return entity.entityTags().stream().anyMatch(tag -> tag.startsWith(POPULATION + name));
    }

    private static int index(Entity entity) {
        String post = entity.entityTags().stream().filter(tag -> tag.startsWith(POPULATION) || tag.startsWith(FAMILY))
                .sorted().findFirst().orElseGet(entity::getStringUUID);
        return Math.floorMod(post.hashCode(), Integer.MAX_VALUE);
    }
}
