// EntitlementCheck.cs — TODO PARA A LOJA (não implementado de propósito).
// A Meta Horizon Store reprova apps que não fazem a verificação de
// entitlement em até 10 s após abrir (VRC). A chamada real usa o Meta
// Platform SDK (pacote com.meta.xr.sdk.platform / Oculus.Platform) e só
// compila depois que o Meta XR All-in-One SDK 81.0 estiver instalado.
// Em teste local (sideload) o jogo roda sem ela — este script só registra
// o TODO e não bloqueia nada.
//
// QUANDO FOR PUBLICAR, descomente o bloco abaixo (com o SDK instalado) e
// chame CheckEntitlement() no Awake, antes de liberar o menu:
//
//   using Oculus.Platform;
//   Core.Initialize();
//   Entitlements.IsUserEntitledToApplication().OnComplete(msg =>
//   {
//       if (msg.IsError)
//       {
//           Debug.LogError("[Entitlement] Usuário sem direito ao app: " + msg.GetError().Message);
//           // TODO: mostrar tela de erro e fechar o app.
//       }
//       else Debug.Log("[Entitlement] OK — usuário tem direito ao app.");
//   });
//
// Referência: developers.meta.com — “Entitlement Check” / Meta Platform SDK.
using UnityEngine;

namespace RTZD.JogoDaVelha
{
    public class EntitlementCheck : MonoBehaviour
    {
        // TODO (loja): ligar a chamada real do Meta Platform SDK (ver acima).
        public bool EntitlementVerified { get; private set; }

        void Awake()
        {
            Debug.LogWarning("[EntitlementCheck] TODO: verificação de entitlement " +
                "não implementada — obrigatória para a Meta Horizon Store, " +
                "não necessária para teste local por sideload.");
        }
    }
}
