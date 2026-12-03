#!/usr/bin/env python3
"""
Generate bundled neural speech assets for 01sudoku using edge-tts + ffmpeg Opus.
Includes 4 Chinese ThinkBox personas plus 1 curated voice each for EN, JA, KO.
"""

import argparse
import asyncio
from pathlib import Path
import subprocess
import sys

try:
    import edge_tts
except ImportError:
    print(
        "Error: edge-tts is not installed. Run via: uv run --with edge-tts python3 tools/scripts/generate_voice_assets.py",
        file=sys.stderr,
    )
    sys.exit(1)

REPO_ROOT = Path(__file__).resolve().parents[2]
OUTPUT_DIR = REPO_ROOT / "apps" / "android" / "app" / "src" / "main" / "assets" / "audio" / "voice"

ZH_PERSONAS = {
    "doubao_cancan": {
        "voice": "zh-CN-XiaoyiNeural",
        "rate": "+4%",
        "pitch": "+6Hz",
    },
    "sun_spark": {
        "voice": "zh-CN-YunxiNeural",
        "rate": "+6%",
        "pitch": "+10Hz",
    },
    "warm_storyteller": {
        "voice": "zh-CN-XiaoxiaoNeural",
        "rate": "+2%",
        "pitch": "+4Hz",
    },
    "explorer_guide": {
        "voice": "zh-CN-YunjianNeural",
        "rate": "+0%",
        "pitch": "+0Hz",
    },
}

ZH_CLIPS = {
    "praise_1": "哇塞！太厉害啦，给你的聪明才智点个大大的赞！",
    "praise_2": "太棒啦！答得又快又准，你简直是个数学小天才！",
    "praise_3": "哈哈，完全正确！这道题可难不倒你呢！",
    "praise_4": "太赞啦！思路非常清晰，为你鼓掌！",
    "victory_perfect_1": "零失误完美通关！这精准度简直无可挑剔！",
    "victory_perfect_2": "一次都没错就解出来了，太神啦，为你鼓掌！",
    "victory_enlightenment_1": "启蒙关顺利通过啦！起步超稳，继续加油哦！",
    "victory_enlightenment_2": "太棒啦！启蒙难度轻松拿下，越来越有数独的感觉啦！",
    "victory_enlightenment_3": "哇，这么快就解开启蒙题了，你学得真快！",
    "victory_beginner_1": "入门难度搞定啦！行、列、宫的排除用得真熟练！",
    "victory_beginner_2": "好厉害！基础推理一气呵成，准备好迎接更高难度了吗？",
    "victory_beginner_3": "太稳啦！入门关轻松通关，你的观察力越来越敏锐了！",
    "victory_intermediate_1": "进阶关也难不倒你！逻辑思维越来越强啦！",
    "victory_intermediate_2": "哇塞！进阶难度顺利攻克，这波推理太丝滑了！",
    "victory_intermediate_3": "干得漂亮！连进阶题都轻松解开，思路非常清晰！",
    "victory_expert_1": "高手难度都能通关，你的大脑简直像超级计算机！",
    "victory_expert_2": "太佩服你了！高手局步步为营，展现真正实力！",
    "victory_expert_3": "震撼全场！能拿下高手难度，你已经是数独达人啦！",
    "victory_master_1": "天哪！大师级数独都被你征服了，请收下我的膝盖！",
    "victory_master_2": "封神之作！大师难度完美破解，你就是真正的数独大师！",
    "victory_master_3": "不可思议！极限大师关都能稳稳拿下，太让人惊叹了！",
    "wrong_1": "嗯？这里好像不太对，好好想一想哦！",
    "wrong_2": "别着急，再仔细看看同行和同列有没有冲突吧！",
    "wrong_3": "没关系，慢慢来，换个思路再试一次！",
    "wrong_4": "差一点点哦，仔细检查一下这个宫里的数字吧！",
    "wrong_5": "小失误不怕，深呼吸，好好想一想！",
    "wrong_6": "再观察一下周围的线索，答案就在眼前哦！",
    "gameover_1": "这次差了一点点，别灰心，重新再来一定能赢！",
    "gameover_2": "没关系，每一次尝试都是在积累经验，我们再来一局吧！",
    "gameover_3": "胜败乃兵家常事，整理一下思路，马上就能翻盘！",
}

LOCALE_VOICES = {
    "en": {
        "cfg": {"voice": "en-US-AriaNeural", "rate": "+4%", "pitch": "+2Hz"},
        "clips": {
            "praise_1": "You are awesome!",
            "praise_2": "Brilliant solve!",
            "praise_3": "Incredible logic!",
            "praise_4": "Great reasoning! Give yourself a round of applause!",
            "victory_perfect_1": "Zero mistakes! That precision was truly flawless!",
            "victory_perfect_2": "Solved without a single slip, simply extraordinary!",
            "victory_enlightenment_1": "Starter puzzle cleared! Great start, keep it going!",
            "victory_enlightenment_2": "Nice job! You breezed through Starter difficulty!",
            "victory_enlightenment_3": "Wow, so fast on Starter! You are catching on quickly!",
            "victory_beginner_1": "Easy difficulty conquered! Smooth row and box scans!",
            "victory_beginner_2": "Awesome logic! Ready to step up to the next level?",
            "victory_beginner_3": "Steady and sharp! Easy puzzle solved with confidence!",
            "victory_intermediate_1": "Medium puzzles cannot stop you! Your logic is getting stronger!",
            "victory_intermediate_2": "Smooth deductions! Medium difficulty cleanly solved!",
            "victory_intermediate_3": "Well played! Clear thinking all the way through Medium!",
            "victory_expert_1": "Hard difficulty cleared! Your mind works like a supercomputer!",
            "victory_expert_2": "Impressive focus! You handled Hard mode like a true pro!",
            "victory_expert_3": "What a performance! Clearing Hard mode makes you a Sudoku ace!",
            "victory_master_1": "Unbelievable! You conquered Master difficulty!",
            "victory_master_2": "Legendary solve! Master level cracked, true Sudoku mastery!",
            "victory_master_3": "Astonishing logic! Even Master difficulty could not hold you back!",
            "wrong_1": "Hmm, that does not look right. Think it through carefully!",
            "wrong_2": "Take your time, check the row and column for conflicts!",
            "wrong_3": "No worries, slow down and try a fresh angle!",
            "wrong_4": "So close! Double-check the digits inside this region.",
            "wrong_5": "Small slip, no problem. Take a breath and think again!",
            "wrong_6": "Look closely at the surrounding clues; the answer is right there!",
            "gameover_1": "Just a little short this time. Do not give up, try again!",
            "gameover_2": "Every attempt builds sharper intuition. Ready for another round?",
            "gameover_3": "Regroup and reset, you have got what it takes to win the next one!",
        },
    },
    "ja": {
        "cfg": {"voice": "ja-JP-NanamiNeural", "rate": "+4%", "pitch": "+2Hz"},
        "clips": {
            "praise_1": "すごい！お見事です！",
            "praise_2": "素晴らしい推理でした！",
            "praise_3": "完璧なロジックです！",
            "praise_4": "見事な推理だったね！拍手！",
            "victory_perfect_1": "ミスゼロの完璧クリア！正確さが光っています！",
            "victory_perfect_2": "一度も間違えずに解けましたね！お見事です！",
            "victory_enlightenment_1": "入門ステージクリア！いいスタートですね！",
            "victory_enlightenment_2": "すごい！入門レベルを余裕で突破しましたね！",
            "victory_enlightenment_3": "あっという間にクリア！のみ込みが早いですね！",
            "victory_beginner_1": "初級クリア！行・列・ブロックの消去が上手です！",
            "victory_beginner_2": "ナイス推理！次のレベルにも挑戦してみませんか？",
            "victory_beginner_3": "安定した観察力ですね！初級を見事に攻略！",
            "victory_intermediate_1": "中級も突破！論理力がぐんぐん伸びていますね！",
            "victory_intermediate_2": "滑らかな推理！中級レベルをしっかりクリア！",
            "victory_intermediate_3": "素晴らしい思考の流れで中級を解き切りました！",
            "victory_expert_1": "上級クリア！まるでスーパーコンピュータのような頭脳！",
            "victory_expert_2": "見事な集中力！上級パズルを着実に攻略しました！",
            "victory_expert_3": "圧倒的な実力！あなたはもう数独マスターの一員です！",
            "victory_master_1": "信じられない！達人レベルを制覇しましたね！",
            "victory_master_2": "伝説級のクリア！達人難易度を完璧に解き明かしました！",
            "victory_master_3": "驚異的なロジック！最高難度も見事に突破です！",
            "wrong_1": "ん？ここは少し違うかも。落ち着いて考えてみよう！",
            "wrong_2": "焦らずに、同じ行と列に重なりがないか見てみよう！",
            "wrong_3": "大丈夫、ゆっくり別の視点から試してみよう！",
            "wrong_4": "惜しい！このブロックの数字をもう一度確認してみて！",
            "wrong_5": "小さなミスは気にせず、深呼吸して考えよう！",
            "wrong_6": "周りの手がかりをよく見れば、答えはすぐそこです！",
            "gameover_1": "今回はあと少しでした！気を落とさずもう一度挑戦しよう！",
            "gameover_2": "失敗も大切な経験です。次のゲームでリベンジしよう！",
            "gameover_3": "頭を整理して、もう一局チャレンジすればきっと勝てます！",
        },
    },
    "ko": {
        "cfg": {"voice": "ko-KR-SunHiNeural", "rate": "+4%", "pitch": "+2Hz"},
        "clips": {
            "praise_1": "정말 최고예요!",
            "praise_2": "멋진 추리였어요!",
            "praise_3": "완벽한 논리력이에요!",
            "praise_4": "생각이 정말 명쾌하네요! 박수 보내드려요!",
            "victory_perfect_1": "실수 제로 완벽 클리어! 정확도가 정말 놀라워요!",
            "victory_perfect_2": "단 한 번의 실수도 없이 풀어냈어요! 대단해요!",
            "victory_enlightenment_1": "입문 단계 통과! 아주 좋은 출발이에요, 계속 힘내세요!",
            "victory_enlightenment_2": "잘했어요! 입문 난이도를 가볍게 넘겼네요!",
            "victory_enlightenment_3": "우와, 입문 퍼즐을 벌써 풀었네요! 실력이 쑥쑥 늘어요!",
            "victory_beginner_1": "초급 난이도 정복! 행과 박스 소거가 정말 매끄럽네요!",
            "victory_beginner_2": "멋진 논리예요! 이제 다음 난이도에 도전해 볼까요?",
            "victory_beginner_3": "차분하고 정확해요! 초급 퍼즐을 당당히 클리어했어요!",
            "victory_intermediate_1": "중급 퍼즐도 거뜬하네요! 논리력이 한층 더 깊어졌어요!",
            "victory_intermediate_2": "부드러운 추리 흐름! 중급 난이도를 깔끔하게 해결했어요!",
            "victory_intermediate_3": "훌륭한 플레이예요! 끝까지 흔들림 없는 사고력이었어요!",
            "victory_expert_1": "고급 난이도 클리어! 두뇌가 슈퍼컴퓨터처럼 작동하네요!",
            "victory_expert_2": "놀라운 집중력이에요! 고급 모드를 진정한 고수처럼 풀어냈어요!",
            "victory_expert_3": "압도적인 실력! 고급까지 정복한 진정한 스도쿠 달인이네요!",
            "victory_master_1": "믿기지 않아요! 마스터 난이도까지 정복하다니 경이로워요!",
            "victory_master_2": "전설적인 플레이! 마스터 단계를 완벽히 해독한 진정한 마스터예요!",
            "victory_master_3": "놀라운 추론력! 극한의 마스터 퍼즐마저 막을 수 없었네요!",
            "wrong_1": "음? 여기는 조금 다른 것 같아요. 차분히 다시 생각해 볼까요?",
            "wrong_2": "서두르지 마세요! 같은 행과 열에 겹치는 숫자가 없는지 살펴보세요.",
            "wrong_3": "괜찮아요, 천천히 다른 각도에서 다시 시도해 봐요!",
            "wrong_4": "거의 다 왔어요! 이 영역 안의 숫자들을 한 번 더 확인해 보세요.",
            "wrong_5": "작은 실수는 괜찮아요. 숨을 고르고 다시 생각해 봐요!",
            "wrong_6": "주변 단서를 자세히 살펴보면 정답이 바로 보일 거예요!",
            "gameover_1": "이번엔 아쉽게 조금 모자랐어요! 포기하지 말고 다시 도전해 봐요!",
            "gameover_2": "모든 시도가 더 날카로운 직관을 만들어 줘요. 한 판 더 도전할까요?",
            "gameover_3": "잠시 숨을 고르고 다시 시작해요! 다음 판은 분명 이길 수 있어요!",
        },
    },
}


async def generate_one(
    sem: asyncio.Semaphore,
    subdir: str,
    cfg: dict,
    clip_id: str,
    text: str,
    force: bool,
) -> None:
    out_path = OUTPUT_DIR / subdir / f"{clip_id}.webm"
    tmp_mp3 = OUTPUT_DIR / subdir / f".{clip_id}.tmp.mp3"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    if not force and out_path.is_file() and out_path.stat().st_size > 1000:
        return

    async with sem:
        last_err: Exception | None = None
        for attempt in range(1, 4):
            try:
                comm = edge_tts.Communicate(
                    text=text,
                    voice=cfg["voice"],
                    rate=cfg["rate"],
                    pitch=cfg["pitch"],
                )
                await comm.save(str(tmp_mp3))
                if not tmp_mp3.is_file() or tmp_mp3.stat().st_size == 0:
                    raise RuntimeError(f"Empty TTS output file: {tmp_mp3}")
                await asyncio.to_thread(
                    subprocess.run,
                    [
                        "ffmpeg", "-y", "-v", "error", "-i", str(tmp_mp3),
                        "-af", "silenceremove=start_periods=1:start_silence=0.04:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_silence=0.06:start_threshold=-45dB,areverse",
                        "-c:a", "libopus", "-b:a", "18k", "-ac", "1", "-ar", "24000", "-application", "voip",
                        str(out_path),
                    ],
                    check=True,
                )
                tmp_mp3.unlink(missing_ok=True)
                if out_path.is_file() and out_path.stat().st_size > 1000:
                    return
                raise RuntimeError(f"Invalid Opus output file: {out_path}")
            except Exception as err:
                tmp_mp3.unlink(missing_ok=True)
                last_err = err
                if attempt < 3:
                    await asyncio.sleep(0.8 * attempt)
        raise RuntimeError(f"Failed to generate {subdir}/{clip_id}: {last_err}") from last_err


async def main_async(force: bool) -> None:
    sem = asyncio.Semaphore(6)
    tasks = [
        generate_one(sem, persona_id, cfg, clip_id, text, force)
        for persona_id, cfg in ZH_PERSONAS.items()
        for clip_id, text in ZH_CLIPS.items()
    ]
    for locale_id, spec in LOCALE_VOICES.items():
        for clip_id, text in spec["clips"].items():
            tasks.append(generate_one(sem, locale_id, spec["cfg"], clip_id, text, force))
    await asyncio.gather(*tasks)
    total = sum(1 for p in OUTPUT_DIR.rglob("*.webm") if p.stat().st_size > 1000)
    print(f"Verified {total} Opus WebM voice assets under {OUTPUT_DIR}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate neural Opus WebM voice assets for 01sudoku.")
    parser.add_argument("--force", action="store_true", help="Regenerate all files even if they already exist.")
    args = parser.parse_args()
    asyncio.run(main_async(force=args.force))


if __name__ == "__main__":
    main()
