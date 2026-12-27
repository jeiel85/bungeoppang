package com.jeiel85.bungeoppang.view

import com.jeiel85.bungeoppang.core.Cart
import com.jeiel85.bungeoppang.core.Filling
import com.jeiel85.bungeoppang.core.Gear
import com.jeiel85.bungeoppang.core.Guest
import com.jeiel85.bungeoppang.core.Knack
import com.jeiel85.bungeoppang.core.Night

/** What things are called and what they do. */
object Words {
    fun name(f: Filling) = when (f) { Filling.BEAN -> "팥"; Filling.CREAM -> "슈크림"; Filling.SWEET -> "고구마"; Filling.PIZZA -> "피자" }
    fun name(g: Guest) = when (g) { Guest.STUDENT -> "학생"; Guest.CLERK -> "퇴근길 회사원"; Guest.GRANNY -> "옆집 할머니"; Guest.KID -> "꼬마"; Guest.COUPLE -> "한 목도리 둘"; Guest.RIDER -> "배달 기사"; Guest.CRITIC -> "미식가"; Guest.CAT -> "길고양이" }
    fun trait(g: Guest) = when (g) { Guest.STUDENT -> "한두 개만 사요"; Guest.CLERK -> "식구 몫까지 넉넉히"; Guest.GRANNY -> "느긋하고 덤을 많이 줘요"; Guest.KID -> "슈크림만 먹어요"; Guest.COUPLE -> "두 맛을 똑같이"; Guest.RIDER -> "급해요. 빠르면 크게 줘요"; Guest.CRITIC -> "노릇한 것만, 세 배로"; Guest.CAT -> "훔쳐 먹어요. 눌러서 쫓아요" }
    fun name(n: Night) = when (n) { Night.PLAIN -> "여느 저녁"; Night.SCHOOL -> "하굣길"; Night.COLD -> "한파"; Night.SNOW -> "함박눈"; Night.FAIR -> "겨울 장터"; Night.CATS -> "고양이 모임" }
    fun effect(n: Night) = when (n) { Night.PLAIN -> "골고루 와요"; Night.SCHOOL -> "학생과 꼬마가 몰려와요"; Night.COLD -> "비싸게 팔리지만 오래 못 기다려요"; Night.SNOW -> "뜸하지만 많이씩 사요"; Night.FAIR -> "연인과 미식가가 많아요"; Night.CATS -> "고양이를 조심해요" }
    fun name(k: Knack) = when (k) {
        Knack.ROW -> "판 한 줄 더"; Knack.FIRE -> "센 불"; Knack.THICK -> "두꺼운 뚜껑"; Knack.LOW -> "약한 불씨"; Knack.EXTRA -> "덤 하나"; Knack.SIGN -> "빨간 등"; Knack.STOVE -> "난로"; Knack.STUFFED -> "속 꽉꽉"; Knack.REGULAR -> "단골"; Knack.RHYTHM -> "장단"; Knack.GLOVE -> "고무장갑"; Knack.SCRAPER -> "쇠 주걱"
    }
    fun effect(k: Knack) = when (k) {
        Knack.ROW -> "틀이 세 개 늘어요"; Knack.FIRE -> "10% 빨리 익어요"; Knack.THICK -> "노릇한 때가 더 길어요"; Knack.LOW -> "타기까지 더 걸려요"; Knack.EXTRA -> "노릇한 것 몇 개마다 하나 더 나와요"; Knack.SIGN -> "손님이 더 자주 와요"
        Knack.STOVE -> "손님이 더 오래 기다려요"; Knack.STUFFED -> "하나에 2원씩 비싸져요"; Knack.REGULAR -> "빨리 주면 덤을 더 받아요"; Knack.RHYTHM -> "연속이 값을 더 올려요"; Knack.GLOVE -> "저녁마다 실수 한 번은 봐줘요"; Knack.SCRAPER -> "조금 탄 것도 제값을 받아요"
    }
    fun name(g: Gear) = when (g) { Gear.IRON -> "무쇠 틀"; Gear.LAMP -> "등불"; Gear.STOOL -> "파란 의자"; Gear.TRAY -> "식힘망"; Gear.PURSE -> "돈주머니" }
    fun effect(g: Gear, n: Int) = when (g) { Gear.IRON -> "노릇한 때가 ${12 * n}% 길어요"; Gear.LAMP -> "저녁 장사가 ${3 * n}초 길어요"; Gear.STOOL -> "손님이 ${6 * n}% 더 기다려요"; Gear.TRAY -> "구운 것을 ${2 * n}개 더 올려 둬요"; Gear.PURSE -> "끝나고 받는 동전이 ${20 * n}% 늘어요" }
    fun name(c: Cart) = when (c) { Cart.PLAIN -> "나무 수레"; Cart.TRICYCLE -> "세발자전거"; Cart.TENT -> "주황 포장마차"; Cart.TRUCK -> "작은 트럭"; Cart.TRAIN -> "증기 기관"; Cart.PALACE -> "기와 가게" }
    fun effect(c: Cart) = c.knack?.let { "'${name(it)}'${if (it == Knack.STOVE) "를" else if (it == Knack.ROW || it == Knack.EXTRA) "를" else "을"} 갖추고 시작해요" } ?: "처음부터 끌던 수레"
}
