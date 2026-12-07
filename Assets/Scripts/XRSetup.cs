// XRSetup.cs — configuração de XR em runtime: XR Origin, 90 Hz, pausa e haptics.
// Cria o XR Origin com os dois controles (ray interactors) se a cena não
// tiver um. Pausa o jogo quando o headset é removido / o menu universal abre
// (Application.focusChanged) — requisito dos VRCs da Meta.
using UnityEngine;
using UnityEngine.XR;
using UnityEngine.XR.Interaction.Toolkit;

namespace RTZD.JogoDaVelha
{
    public class XRSetup : MonoBehaviour
    {
        void Awake()
        {
            Application.targetFrameRate = 90; // Quest 3: alvo 90 Hz (mínimo 72 Hz)
            QualitySettings.vSyncCount = 0;
            EnsureXROrigin();
            Application.focusChanged += OnFocusChanged;
        }

        void OnDestroy() => Application.focusChanged -= OnFocusChanged;

        void OnFocusChanged(bool hasFocus)
        {
            // Headset removido ou menu universal aberto: pausa o jogo.
            Time.timeScale = hasFocus ? 1f : 0f;
            if (!hasFocus)
                Debug.Log("[XRSetup] Foco perdido (headset removido / menu) — jogo pausado.");
        }

        void EnsureXROrigin()
        {
            if (FindObjectOfType<XROrigin>() != null) return;
            var origin = new GameObject("XR Origin");
            origin.transform.position = Vector3.zero;
            var xrOrigin = origin.AddComponent<XROrigin>();
            xrOrigin.CameraFloorOffsetObject = new GameObject("Camera Offset");
            xrOrigin.CameraFloorOffsetObject.transform.SetParent(origin.transform, false);
            var cam = Camera.main;
            if (cam == null)
            {
                var camObj = new GameObject("Main Camera");
                cam = camObj.AddComponent<Camera>();
                cam.tag = "MainCamera";
            }
            cam.transform.SetParent(xrOrigin.CameraFloorOffsetObject.transform, false);
            cam.transform.localPosition = new Vector3(0f, 1.6f, 0f);
            xrOrigin.Camera = cam;

            // Controles esquerdo/direito com ray interactor (XRI 2.x).
            CreateController(origin.transform, XRNode.LeftHand, "Left Controller");
            CreateController(origin.transform, XRNode.RightHand, "Right Controller");
        }

        void CreateController(Transform parent, XRNode node, string name)
        {
            var go = new GameObject(name);
            go.transform.SetParent(parent, false);
            // O XR Controller (Action-based) é configurado pelo XRI no editor;
            // em runtime garantimos ao menos o ray interactor + linha.
            var ray = go.AddComponent<UnityEngine.XR.Interaction.Toolkit.Interactors.XRRayInteractor>();
            ray.rayOriginTransform = go.transform;
            var line = go.AddComponent<UnityEngine.XR.Interaction.Toolkit.XRInteractorLineVisual>();
        }

        /// <summary>Vibração curta no controle que fez a jogada.</summary>
        public static void SendHapticPulse(float amplitude, float duration)
        {
            foreach (XRNode node in new[] { XRNode.LeftHand, XRNode.RightHand })
            {
                var device = InputDevices.GetDeviceAtXRNode(node);
                if (device.TryGetHapticCapabilities(out var caps) && caps.supportsImpulse)
                    device.SendHapticImpulse(0, amplitude, duration);
            }
        }
    }
}
