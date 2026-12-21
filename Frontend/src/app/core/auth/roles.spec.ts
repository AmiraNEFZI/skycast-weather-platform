import { describe, expect, it } from 'vitest';
import { sessionFromToken } from './roles';

describe('sessionFromToken', () => {
  it('retourne visitor sans jeton', () => {
    expect(sessionFromToken(undefined)).toEqual({ role: 'visitor' });
    expect(sessionFromToken({})).toEqual({ role: 'visitor' });
  });

  it('extrait user depuis realm_access', () => {
    const result = sessionFromToken({
      sub: 'user-123',
      given_name: 'Karim',
      realm_access: { roles: ['user'] },
    });
    expect(result).toEqual({ role: 'user', accountId: 'user-123', name: 'Karim' });
  });

  it('extrait admin depuis resource_access (rôle client)', () => {
    const result = sessionFromToken({
      sub: 'admin-456',
      preferred_username: 'amira.admin',
      resource_access: {
        'irrigation-service': { roles: ['admin'] },
      },
    });
    expect(result).toEqual({ role: 'admin', accountId: 'admin-456', name: 'amira.admin' });
  });

  it('utilise "Utilisateur" par défaut si aucun nom', () => {
    const result = sessionFromToken({
      sub: 'user-789',
      realm_access: { roles: ['user'] },
    });
    expect(result.role).toBe('user');
    if (result.role !== 'visitor') {
      expect(result.name).toBe('Utilisateur');
    }
  });

  it('évite les doublons : admin apparaît une seule fois', () => {
    const result = sessionFromToken({
      sub: 'admin-999',
      realm_access: { roles: ['admin', 'user'] },
      resource_access: {
        'irrigation-service': { roles: ['admin'] },
        'other-service': { roles: ['user'] },
      },
    });
    // Si admin dans les rôles → role = 'admin'
    expect(result.role).toBe('admin');
  });
});
