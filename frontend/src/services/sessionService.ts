import apiClient from './apiClient';
import { getSession } from '../hooks/useSession';

export const sessionService = {
  /**
   * Check if session is still valid on the server
   */
  async validateSession(): Promise<boolean> {
    try {
      const { token } = getSession();
      if (!token) {
        return false;
      }

      const response = await apiClient.get('/api/v1/auth/validate');
      return response.data.valid === true;
    } catch (error) {
      console.error('Session validation failed:', error);
      return false;
    }
  },

  /**
   * Refresh session to extend expiration time
   */
  async refreshSession(): Promise<string | null> {
    try {
      const { token } = getSession();
      if (!token) {
        return null;
      }

      const response = await apiClient.post('/api/v1/auth/refresh');
      return response.data.accessToken;
    } catch (error) {
      console.error('Session refresh failed:', error);
      return null;
    }
  },

  /**
   * Check session periodically (every 15 minutes)
   * Refresh if valid, logout if invalid
   */
  startSessionMonitor(intervalMinutes = 15) {
    const intervalMs = intervalMinutes * 60 * 1000;
    
    return setInterval(async () => {
      const isValid = await this.validateSession();
      
      if (isValid) {
        // Session is valid, refresh it to extend expiration
        await this.refreshSession();
        console.log('✅ Session refreshed');
      } else {
        // Session is invalid or expired
        console.warn('⚠️ Session invalid, logging out...');
        window.location.href = '/login';
      }
    }, intervalMs);
  },

  /**
   * Get remaining session time in seconds
   */
  getSessionTimeRemaining(): number | null {
    try {
      const { token } = getSession();
      if (!token) {
        return null;
      }

      // JWT decode (basic - for reference only, we use session tokens not JWT)
      // This would need to be stored server-side
      return null;
    } catch (error) {
      return null;
    }
  },
};

