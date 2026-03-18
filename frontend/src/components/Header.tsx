import React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { LogOut, Menu, X, Shield } from 'lucide-react';
import { useState } from 'react';

export const Header: React.FC = () => {
  const navigate = useNavigate();
  const { username, logout, isAuthenticated } = useAuthStore();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <header className="bg-gradient-to-r from-blue-600 to-blue-800 text-white shadow-lg">
      <div className="container mx-auto px-4 py-4">
        <div className="flex justify-between items-center">
          {/* Logo */}
          <Link to="/" className="flex items-center gap-2 text-2xl font-bold hover:text-blue-100 transition">
            <Shield size={32} />
            <span>VulTracker</span>
          </Link>

          {/* Desktop Navigation */}
          <nav className="hidden md:flex items-center gap-6">
            {isAuthenticated() && (
              <>
                <Link to="/dashboard" className="hover:text-blue-100 transition">
                  Dashboard
                </Link>
                <Link to="/vulnerabilities" className="hover:text-blue-100 transition">
                  Vulnerabilities
                </Link>
                <Link to="/scan" className="hover:text-blue-100 transition">
                  Scan
                </Link>
                <Link to="/nvd-database" className="hover:text-blue-100 transition">
                  NVD Database
                </Link>
                <Link to="/cves" className="hover:text-blue-100 transition">
                  CVE Search
                </Link>
              </>
            )}
          </nav>

          {/* Auth Section */}
          <div className="hidden md:flex items-center gap-4">
            {isAuthenticated() ? (
              <>
                <span className="text-sm">Welcome, {username}</span>
                <button
                  onClick={handleLogout}
                  className="flex items-center gap-2 bg-red-600 hover:bg-red-700 px-4 py-2 rounded-lg transition"
                >
                  <LogOut size={18} />
                  Logout
                </button>
              </>
            ) : (
              <>
                <Link
                  to="/login"
                  className="hover:text-blue-100 transition px-4 py-2"
                >
                  Login
                </Link>
                <Link
                  to="/register"
                  className="bg-blue-500 hover:bg-blue-400 px-4 py-2 rounded-lg transition"
                >
                  Register
                </Link>
              </>
            )}
          </div>

          {/* Mobile Menu Button */}
          <button
            className="md:hidden"
            onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
          >
            {mobileMenuOpen ? <X size={24} /> : <Menu size={24} />}
          </button>
        </div>

        {/* Mobile Navigation */}
        {mobileMenuOpen && (
          <nav className="md:hidden mt-4 pb-4 border-t border-blue-500 pt-4">
            {isAuthenticated() && (
              <>
                <Link
                  to="/dashboard"
                  className="block py-2 hover:text-blue-100 transition"
                  onClick={() => setMobileMenuOpen(false)}
                >
                  Dashboard
                </Link>
                <Link
                  to="/vulnerabilities"
                  className="block py-2 hover:text-blue-100 transition"
                  onClick={() => setMobileMenuOpen(false)}
                >
                  Vulnerabilities
                </Link>
                <Link
                  to="/scan"
                  className="block py-2 hover:text-blue-100 transition"
                  onClick={() => setMobileMenuOpen(false)}
                >
                  Scan POM
                </Link>
                <Link
                  to="/nvd-database"
                  className="block py-2 hover:text-blue-100 transition"
                  onClick={() => setMobileMenuOpen(false)}
                >
                  NVD Database
                </Link>
                <Link
                  to="/cves"
                  className="block py-2 hover:text-blue-100 transition"
                  onClick={() => setMobileMenuOpen(false)}
                >
                  CVE Search
                </Link>
                <button
                  onClick={() => {
                    handleLogout();
                    setMobileMenuOpen(false);
                  }}
                  className="w-full text-left py-2 text-red-300 hover:text-red-100 transition"
                >
                  Logout
                </button>
              </>
            )}
          </nav>
        )}
      </div>
    </header>
  );
};

