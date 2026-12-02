import { broadcastResponseToMainFrame } from '@azure/msal-browser/redirect-bridge';

void broadcastResponseToMainFrame().catch((error) => {
    console.error('No se pudo devolver la respuesta de autenticación a la ventana principal.', error);
    document.body.textContent = 'No se pudo completar la autenticación. Cierra esta ventana e inténtalo de nuevo.';
});
