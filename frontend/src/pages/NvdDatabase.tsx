import React, { useState, useEffect } from 'react';
import { vulnerabilityAPI, Vulnerability, cveAPI } from '../api/endpoints';
import { VulnerabilityCard } from '../components/VulnerabilityCard';
import { Loader, AlertCircle, Search, Database } from 'lucide-react';

export const NvdDatabase: React.FC = () => {
  const [vulnerabilities, setVulnerabilities] = useState<Vulnerability[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [searchKeyword, setSearchKeyword] = useState('');
  const [filterSeverity, setFilterSeverity] = useState('');
  const [mode, setMode] = useState<'database' | 'search'>('database');

  useEffect(() => {
    if (mode === 'database') {
      fetchDatabaseVulnerabilities();
    }
  }, [page, filterSeverity, mode]);

  const fetchDatabaseVulnerabilities = async () => {
    try {
      setLoading(true);
      setError('');

      let response;

      if (filterSeverity) {
        response = await vulnerabilityAPI.filterBySeverity(filterSeverity, page, 10);
      } else {
        response = await vulnerabilityAPI.getAll(page, 10);
      }

      setVulnerabilities(response.data.content);
      setTotalPages(response.data.totalPages);
    } catch (err) {
      setError('Failed to load vulnerabilities from database');
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  const handleSearchCVE = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchKeyword.trim()) {
      setError('Please enter a search keyword');
      return;
    }

    try {
      setLoading(true);
      setError('');
      setPage(0);

      // Search in NVD
      const results = await cveAPI.search(searchKeyword);
      setVulnerabilities(results.data || []);
      setTotalPages(1);
    } catch (err) {
      setError('Failed to search CVEs. Please check the keyword and try again.');
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  const handleSwitchToDatabase = () => {
    setMode('database');
    setSearchKeyword('');
    setPage(0);
    fetchDatabaseVulnerabilities();
  };

  const handleSwitchToSearch = () => {
    setMode('search');
    setFilterSeverity('');
  };

  return (
    <div className="min-h-screen bg-gray-50 py-8">
      <div className="container mx-auto px-4">
        <h1 className="text-4xl font-bold text-gray-800 mb-8">NVD Database & Search</h1>

        {/* Mode Selector */}
        <div className="flex gap-4 mb-8">
          <button
            onClick={handleSwitchToDatabase}
            className={`flex items-center gap-2 px-6 py-3 rounded-lg font-semibold transition ${
              mode === 'database'
                ? 'bg-blue-600 text-white'
                : 'bg-white border border-gray-300 text-gray-700 hover:bg-gray-50'
            }`}
          >
            <Database size={20} />
            Local Database
          </button>
          <button
            onClick={handleSwitchToSearch}
            className={`flex items-center gap-2 px-6 py-3 rounded-lg font-semibold transition ${
              mode === 'search'
                ? 'bg-blue-600 text-white'
                : 'bg-white border border-gray-300 text-gray-700 hover:bg-gray-50'
            }`}
          >
            <Search size={20} />
            Search NVD
          </button>
        </div>

        {/* Search/Filter Section */}
        <div className="bg-white rounded-lg shadow-md p-6 mb-8">
          {mode === 'database' ? (
            <div>
              <h2 className="text-xl font-bold text-gray-800 mb-4">Browse Local Vulnerabilities</h2>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                <div>
                  <label className="block text-sm font-semibold mb-2">Filter by Severity</label>
                  <select
                    value={filterSeverity}
                    onChange={(e) => {
                      setFilterSeverity(e.target.value);
                      setPage(0);
                    }}
                    className="w-full px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:border-blue-500"
                  >
                    <option value="">All Severities</option>
                    <option value="critical">Critical</option>
                    <option value="high">High</option>
                    <option value="medium">Medium</option>
                    <option value="low">Low</option>
                  </select>
                </div>
                <div className="flex items-end">
                  <button
                    onClick={() => {
                      setFilterSeverity('');
                      setPage(0);
                    }}
                    className="w-full px-4 py-2 border border-gray-300 rounded-lg hover:bg-gray-50 transition"
                  >
                    Reset
                  </button>
                </div>
              </div>
            </div>
          ) : (
            <div>
              <h2 className="text-xl font-bold text-gray-800 mb-4">Search National Vulnerability Database</h2>
              <form onSubmit={handleSearchCVE} className="space-y-4">
                <div className="flex gap-2">
                  <input
                    type="text"
                    placeholder="Search by package name, CVE ID, or keyword (e.g., log4j, CVE-2024-12345)..."
                    value={searchKeyword}
                    onChange={(e) => setSearchKeyword(e.target.value)}
                    className="flex-1 px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:border-blue-500"
                  />
                  <button
                    type="submit"
                    disabled={loading}
                    className="flex items-center gap-2 bg-blue-600 text-white px-6 py-2 rounded-lg hover:bg-blue-700 transition disabled:bg-gray-400 disabled:cursor-not-allowed"
                  >
                    <Search size={20} />
                    Search
                  </button>
                </div>
                <p className="text-sm text-gray-600">
                  💡 Tips: Search for package names (log4j, springframework) or CVE IDs (CVE-2024-12345) to find vulnerabilities and their safe versions.
                </p>
              </form>
            </div>
          )}
        </div>

        {/* Error Message */}
        {error && (
          <div className="mb-4 p-4 bg-red-100 border border-red-400 text-red-700 rounded-lg flex items-center gap-2">
            <AlertCircle size={20} />
            {error}
          </div>
        )}

        {/* Loading */}
        {loading ? (
          <div className="flex justify-center items-center py-12">
            <Loader className="animate-spin text-blue-600" size={40} />
          </div>
        ) : vulnerabilities.length > 0 ? (
          <>
            {/* Results Info */}
            <div className="mb-4 p-3 bg-blue-50 border border-blue-200 rounded-lg">
              <p className="text-sm text-blue-800">
                Found <span className="font-bold">{vulnerabilities.length}</span> vulnerabilities
                {mode === 'search' && ' from NVD'}
              </p>
            </div>

            {/* Vulnerabilities Grid */}
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4 mb-8">
              {vulnerabilities.map((vuln) => (
                <VulnerabilityCard
                  key={vuln.id}
                  vulnerability={vuln}
                />
              ))}
            </div>

            {/* Pagination - only show for database mode */}
            {mode === 'database' && totalPages > 1 && (
              <div className="flex justify-center gap-2">
                <button
                  onClick={() => setPage(Math.max(0, page - 1))}
                  disabled={page === 0}
                  className="px-4 py-2 border border-gray-300 rounded-lg hover:bg-gray-50 transition disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  Previous
                </button>
                <span className="px-4 py-2 text-gray-700 font-semibold">
                  Page {page + 1} of {totalPages}
                </span>
                <button
                  onClick={() => setPage(Math.min(totalPages - 1, page + 1))}
                  disabled={page >= totalPages - 1}
                  className="px-4 py-2 border border-gray-300 rounded-lg hover:bg-gray-50 transition disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  Next
                </button>
              </div>
            )}
          </>
        ) : (
          <div className="text-center py-12 bg-white rounded-lg border border-gray-200">
            <AlertCircle size={48} className="mx-auto text-gray-400 mb-4" />
            <p className="text-gray-600 text-lg">
              {mode === 'database'
                ? 'No vulnerabilities in database'
                : 'No results found. Try a different search term.'}
            </p>
            <p className="text-gray-500 text-sm mt-2">
              {mode === 'search' && 'Example: "log4j" or "CVE-2024-12345"'}
            </p>
          </div>
        )}
      </div>
    </div>
  );
};

