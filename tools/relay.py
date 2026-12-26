#!/usr/bin/env python3
"""Stands in for a tunnel program (Porthole, playit): what comes to 127.0.0.2 goes on to the server at 127.0.0.1, game (TCP) and voice (UDP).
Shows that a guest who joins through a tunnel also gets the voice chat. Usage: relay.py TCP_PORT UDP_PORT"""
import socket
import sys
import threading

HERE, THERE = '127.0.0.2', '127.0.0.1'
tcp_port, udp_port = int(sys.argv[1]), int(sys.argv[2])


def pump(a, b):
    try:
        while data := a.recv(65536):
            b.sendall(data)
    except OSError:
        pass
    for s in (a, b):
        try:
            s.shutdown(socket.SHUT_RDWR)
        except OSError:
            pass


def tcp():
    with socket.create_server((HERE, tcp_port)) as srv:
        while True:
            guest, _ = srv.accept()
            host = socket.create_connection((THERE, tcp_port))
            print('game: a guest came through the tunnel', flush=True)
            for pair in ((guest, host), (host, guest)):
                threading.Thread(target=pump, args=pair, daemon=True).start()


def udp():
    srv = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    srv.bind((HERE, udp_port))
    links, count = {}, {'to server': 0, 'to guest': 0}

    def note(way):
        count[way] += 1
        if count[way] in (1, 10, 100, 1000):
            print(f'voice: {count[way]} packets {way}', flush=True)

    def back(guest, link):
        while True:
            srv.sendto(link.recv(65536), guest)
            note('to guest')

    while True:
        data, guest = srv.recvfrom(65536)
        if guest not in links:
            links[guest] = link = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            link.connect((THERE, udp_port))
            threading.Thread(target=back, args=(guest, link), daemon=True).start()
        links[guest].send(data)
        note('to server')


threading.Thread(target=udp, daemon=True).start()
tcp()
