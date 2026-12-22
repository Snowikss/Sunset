#!/usr/bin/env python3
"""A stand-in for OBS in the test: the same WebSocket protocol, password included, but the video is an empty file.
The microphone speaks for the first 20 seconds of every recording, then there is only the noise of the room."""
import asyncio
import base64
import hashlib
import json
import random
import sys
import time
from pathlib import Path

import websockets

FOLDER, PASSWORD = Path(sys.argv[1]), sys.argv[2]
SALT, CHALLENGE = 'c2FsdA==', 'Y2hhbGxlbmdl'
started = None


def digest(text):
    return base64.b64encode(hashlib.sha256(text.encode()).digest()).decode()


async def serve(ws):
    global started

    async def say(op, d):
        await ws.send(json.dumps({'op': op, 'd': d}))

    async def meters():
        while True:
            await asyncio.sleep(0.05)
            talking = started and time.time() - started < 20
            level = 0.1 * random.uniform(0.7, 1) if talking else 0.001
            await say(5, {'eventType': 'InputVolumeMeters', 'eventIntent': 65536, 'eventData': {'inputs': [
                {'inputName': 'Desktop Audio', 'inputLevelsMul': [[0.5, 0.5, 0.5]] * 2},
                {'inputName': 'Mic/Aux', 'inputLevelsMul': [[level / 2, level, level]]}]}})

    await say(0, {'obsWebSocketVersion': '5.5.0', 'rpcVersion': 1, 'authentication': {'challenge': CHALLENGE, 'salt': SALT}})
    hello = json.loads(await ws.recv())['d']
    if hello.get('authentication') != digest(digest(PASSWORD + SALT) + CHALLENGE):
        print('WRONG PASSWORD', flush=True)
        return await ws.close(4009, 'Authentication failed')
    await say(2, {'negotiatedRpcVersion': 1})
    print('client accepted', flush=True)
    task = asyncio.create_task(meters())
    try:
        async for text in ws:
            r = json.loads(text)['d']
            kind, data, ok, event = r['requestType'], {}, True, None
            if kind == 'GetSpecialInputs':
                data = {'desktop1': 'Desktop Audio', 'desktop2': None, 'mic1': 'Mic/Aux', 'mic2': None, 'mic3': None, 'mic4': None}
            elif kind == 'GetInputList':
                data = {'inputs': [{'inputName': 'Mic/Aux', 'inputKind': 'wasapi_input_capture', 'unversionedInputKind': 'wasapi_input_capture'}]}
            elif kind == 'GetVideoSettings':
                data = {'fpsNumerator': 60, 'fpsDenominator': 1}
            elif kind == 'GetRecordStatus':
                data = {'outputActive': started is not None, 'outputPaused': False, 'outputTimecode': '', 'outputBytes': 0,
                        'outputDuration': int((time.time() - started) * 1000) if started else 0}
            elif kind == 'StartRecord':
                ok = started is None
                started = started or time.time()
                event = ('OBS_WEBSOCKET_OUTPUT_STARTED', True, None)
            elif kind == 'StopRecord':
                ok = started is not None
                if ok:
                    path = FOLDER / time.strftime('%Y-%m-%d %H-%M-%S.mkv', time.localtime(started))
                    path.touch()
                    started, event = None, ('OBS_WEBSOCKET_OUTPUT_STOPPED', False, str(path))
            if kind.endswith('Record'):
                print(kind, ok, flush=True)
            await say(7, {'requestType': kind, 'requestId': r['requestId'], 'requestStatus': {'result': ok, 'code': 100 if ok else 500}, 'responseData': data})
            if event and ok:
                await asyncio.sleep(0.5)
                await say(5, {'eventType': 'RecordStateChanged', 'eventIntent': 64,
                              'eventData': {'outputState': event[0], 'outputActive': event[1], 'outputPath': event[2]}})
    finally:
        task.cancel()


async def main():
    async with websockets.serve(serve, '127.0.0.1', 4466, subprotocols=['obswebsocket.json']):
        await asyncio.Future()

asyncio.run(main())
