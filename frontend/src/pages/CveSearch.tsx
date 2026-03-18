import React, { useState } from 'react';
import { cveAPI, Vulnerability } from '../api/endpoints';
import { VulnerabilityCard } from '../components/VulnerabilityCard';
import { Search, Loader, AlertCircle } from 'lucide-react';

export const CveSearch: React.FC = () => {
  const [searchTerm, setSearchTerm] = useState('');
  const [results, setResults] = useState<Vulnerability[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [searched, setSearched] = useState(false);

  const handleSearch = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchTerm.trim()) {
      setError('Please enter a search term');
      return;
    }

    setLoading(true);
    setError('');
    setResults([]);

    try {
      const response = await cveAPI.search(searchTerm);
      setResults(response.data);
      setSearched(true);
    } catch (err: any) {
      setError(
        err.response?.data?.message ||
          'Failed to search CVEs. Please try again.'
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-gray-50 py-8">
      <div className="container mx-auto px-4">
        <h1 className="text-4xl font-bold text-gray-800 mb-4">CVE Search</h1>
        <p className="text-gray-600 mb-8">
          Search the National Vulnerability Database (NVD) for CVEs
        </p>

        {/* Search Form */}
        <div className="bg-white rounded-lg shadow-md p-8 mb-8">
          <form onSubmit={handleSearch}>
            <div className="flex gap-2">
              <input
                type="text"
                placeholder="Search CVEs by keyword (e.g., 'log4j', 'spring', 'opencv')..."
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                className="flex-1 px-4 py-3 border border-gray-300 rounded-lg focus:outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-200"
              />
              <button
                type="submit"
                disabled={loading}
                className="flex items-center gap-2 bg-blue-600 text-white px-8 py-3 rounded-lg hover:bg-blue-700 transition disabled:opacity-50 disabled:cursor-not-allowed"
              >
                {loading ? (
                  <Loader className="animate-spin" size={20} />
                ) : (
                  <Search size={20} />
                )}
                {loading ? 'Searching...' : 'Search'}
              </button>
            </div>
          </form>

          {error && (
            <div className="mt-4 p-4 bg-red-100 border border-red-400 text-red-700 rounded-lg flex items-center gap-2">
              <AlertCircle size={20} />
              {error}
            </div>
          )}
        </div>

        {/* Results */}
        {searched && (
          <div>
            <h2 className="text-2xl font-bold text-gray-800 mb-4">
              Results for "{searchTerm}" ({results.length})
            </h2>

            {results.length > 0 ? (
              <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                {results.map((vuln) => (
                  <VulnerabilityCard key={vuln.id} vulnerability={vuln} />
                ))}
              </div>
            ) : (
              <div className="text-center py-12 bg-white rounded-lg border border-gray-200">
                <AlertCircle size={48} className="mx-auto text-gray-400 mb-4" />
                <p className="text-gray-600 text-lg">
                  No CVEs found for "{searchTerm}"
                </p>
                <p className="text-gray-500 text-sm">
                  Try a different keyword or check the spelling
                </p>
              </div>
            )}
          </div>
        )}

        {/* Initial State */}
        {!searched && (
          <div className="text-center py-12 bg-white rounded-lg border border-gray-200">
            <Search size={48} className="mx-auto text-gray-400 mb-4" />
            <p className="text-gray-600 text-lg">
              Start searching for CVEs above
            </p>
            <p className="text-gray-500 text-sm mt-2">
              Search by component name, CVE ID, or vulnerability type
            </p>
          </div>
        )}
      </div>
    </div>
  );
};

