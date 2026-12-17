import type { Session } from '../session/session-provider';

/**
 * Extrait une session SkyCast depuis un jeton JWT Keycloak décodé.
 * - Visiteur si aucun jeton.
 * - Admin si le jeton contient le rôle 'admin' (realm ou client).
 * - User sinon (tout utilisateur connecté).
 */
export function sessionFromToken(parsed: Record<string, any> | undefined): Session {
  if (!parsed || !parsed['sub']) {
    return { role: 'visitor' };
  }

  // Collecter les rôles : realm_access.roles + tous les resource_access.*.roles
  const roles = new Set<string>();
  
  // Rôles du realm
  if (Array.isArray(parsed['realm_access']?.roles)) {
    parsed['realm_access'].roles.forEach((role: string) => roles.add(role));
  }
  
  // Rôles des clients (resource_access)
  if (parsed['resource_access'] && typeof parsed['resource_access'] === 'object') {
    Object.values(parsed['resource_access']).forEach((clientAccess: any) => {
      if (Array.isArray(clientAccess?.roles)) {
        clientAccess.roles.forEach((role: string) => roles.add(role));
      }
    });
  }

  // Déterminer le rôle SkyCast
  const role = roles.has('admin') ? 'admin' : 'user';
  
  return {
    role,
    accountId: parsed['sub'],
    name: parsed['given_name'] || parsed['preferred_username'] || 'Utilisateur',
  };
}
