// LanDiscovery.cs — descoberta de salas em LAN por broadcast UDP.
// O host anuncia "JogoDaVelhaVR|IP" a cada 1 s na porta 7778 (broadcast
// 255.255.255.255). O cliente escuta e devolve a lista de salas. Sem
// servidor externo. Se o roteador bloquear broadcast (AP isolation), use o
// IP manual na UI — o jogo em si (porta 7777) não depende da descoberta.
using System;
using System.Collections.Generic;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Threading;
using UnityEngine;

namespace RTZD.JogoDaVelha
{
    public class LanDiscovery : MonoBehaviour
    {
        const string Magic = "JogoDaVelhaVR";
        const int BroadcastIntervalMs = 1000;

        Thread broadcastThread, listenThread;
        UdpClient broadcaster, listener;
        volatile bool advertising, listening;
        readonly List<string> foundRooms = new List<string>();
        readonly object roomsLock = new object();
        Action<List<string>> onRoomsFound;

        public void StartAdvertising(string localIp)
        {
            StopAdvertising();
            advertising = true;
            broadcastThread = new Thread(() =>
            {
                try
                {
                    broadcaster = new UdpClient { EnableBroadcast = true };
                    var endpoint = new IPEndPoint(IPAddress.Broadcast, LanNetworkManager.DiscoveryPort);
                    byte[] payload = Encoding.UTF8.GetBytes($"{Magic}|{localIp}");
                    while (advertising)
                    {
                        broadcaster.Send(payload, payload.Length, endpoint);
                        Thread.Sleep(BroadcastIntervalMs);
                    }
                }
                catch (Exception e) { Debug.LogWarning($"[LanDiscovery] broadcast falhou: {e.Message}"); }
            }) { IsBackground = true };
            broadcastThread.Start();
        }

        public void StopAdvertising()
        {
            advertising = false;
            try { broadcaster?.Close(); } catch { /* ignore */ }
            broadcaster = null;
        }

        /// <summary>Cliente: escuta por 3 s e devolve as salas encontradas.</summary>
        public void StartListening(Action<List<string>> callback)
        {
            onRoomsFound = callback;
            lock (roomsLock) foundRooms.Clear();
            StopListening();
            listening = true;
            listenThread = new Thread(() =>
            {
                try
                {
                    listener = new UdpClient(LanNetworkManager.DiscoveryPort);
                    listener.Client.ReceiveTimeout = 3000;
                    var remote = new IPEndPoint(IPAddress.Any, 0);
                    var deadline = DateTime.UtcNow.AddSeconds(3);
                    while (listening && DateTime.UtcNow < deadline)
                    {
                        try
                        {
                            byte[] data = listener.Receive(ref remote);
                            string msg = Encoding.UTF8.GetString(data);
                            if (!msg.StartsWith(Magic)) continue;
                            string ip = msg.Substring(Magic.Length + 1);
                            string label = $"Sala Quest ({ip})";
                            lock (roomsLock)
                                if (!foundRooms.Contains(label)) foundRooms.Add(label);
                        }
                        catch (SocketException) { /* timeout — fim da janela de escuta */ break; }
                    }
                }
                catch (Exception e) { Debug.LogWarning($"[LanDiscovery] escuta falhou: {e.Message}"); }
                finally { listening = false; }
            }) { IsBackground = true };
            listenThread.Start();
            // Entrega o resultado na thread principal (Unity não aceita UI de outra thread).
            StartCoroutine(DeliverResults());
        }

        System.Collections.IEnumerator DeliverResults()
        {
            while (listening) yield return null;
            List<string> copy;
            lock (roomsLock) copy = new List<string>(foundRooms);
            onRoomsFound?.Invoke(copy);
        }

        public void StopListening()
        {
            listening = false;
            try { listener?.Close(); } catch { /* ignore */ }
            listener = null;
        }

        void OnDestroy()
        {
            StopAdvertising();
            StopListening();
        }
    }
}
