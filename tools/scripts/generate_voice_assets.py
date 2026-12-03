#!/usr/bin/env python3
"""
Generate bundled neural speech assets for 01sudoku using edge-tts
with the 4 calibrated ThinkBox voice personas.
"""

import argparse
import asyncio
from pathlib import Path
import subprocess
import sys

try:
    import edge_tts
except ImportError:
    print("Error: edge-tts is not installed. Run via: uv run --with edge-tts python3 tools/scripts/generate_voice_assets.py", file=sys.stderr)
    sys.exit(1)

REPO_ROOT = Path(__file__).resolve().parents[2]
OUTPUT_DIR = REPO_ROOT / "apps" / "android" / "app" / "src" / "main" / "assets" / "audio" / "voice"

PERSONAS = {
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

CLIPS = {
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


async def generate_one(
    sem: asyncio.Semaphore,
    persona_id: str,
    cfg: dict,
    clip_id: str,
    text: str,
    force: bool,
) -> None:
    out_path = OUTPUT_DIR / persona_id / f"{clip_id}.webm"
    tmp_mp3 = OUTPUT_DIR / persona_id / f".{clip_id}.tmp.mp3"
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
        raise RuntimeError(f"Failed to generate {persona_id}/{clip_id}: {last_err}") from last_err


async def main_async(force: bool) -> None:
    sem = asyncio.Semaphore(6)
    tasks = [
        generate_one(sem, persona_id, cfg, clip_id, text, force)
        for persona_id, cfg in PERSONAS.items()
        for clip_id, text in CLIPS.items()
    ]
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
