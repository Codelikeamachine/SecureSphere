import React, { useState, useEffect } from 'react';
import { vulnerabilityAPI, Vulnerability } from '../api/endpoints';
import { VulnerabilityCard } from '../components/VulnerabilityCard';
import { Loader, AlertCircle, Search } from 'lucide-react';

export const Vulnerabilities: React.FC = () => {
  const [vulnerabilities, setVulnerabilities] = useState<Vulnerability[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [searchKeyword, setSearchKeyword] = useState('');
  const [filterSeverity, setFilterSeverity] = useState('');
  const [filterStatus, setFilterStatus] = useState('');

  useEffect(() => {
    fetchVulnerabilities();
  }, [page, searchKeyword, filterSeverity, filterStatus]);

  const fetchVulnerabilities = async () => {
    try {
      setLoading(true);
      setError('');

      let response;

      if (searchKeyword) {
        response = await vulnerabilityAPI.search(searchKeyword, page, 10);
      } else if (filterSeverity && filterStatus) {
        response = await vulnerabilityAPI.filterByCombined(
          filterSeverity,
          filterStatus,
          page,
          10
        );
      } else if (filterSeverity) {
        response = await vulnerabilityAPI.filterBySeverity(filterSeverity, page, 10);
      } else if (filterStatus) {
        response = await vulnerabilityAPI.filterByStatus(filterStatus, page, 10);
      } else {
        response = await vulnerabilityAPI.getAll(page, 10);
      }

      setVulnerabilities(response.data.content);
      setTotalPages(response.data.totalPages);
    } catch (err) {
      setError('Failed to load vulnerabilities');
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    setPage(0);
  };

  const handleReset = () => {
    setSearchKeyword('');
    setFilterSeverity('');
    setFilterStatus('');
    setPage(0);
  };

  const handleDelete = async (id: number) => {
    if (confirm('Are you sure you want to delete this vulnerability?')) {
      try {
        await vulnerabilityAPI.delete(id);
        fetchVulnerabilities();
      } catch (err) {
        setError('Failed to delete vulnerability');
      }
    }
  };

  return (
    <div className="min-h-screen bg-gray-50 py-8">
      <div className="container mx-auto px-4">
        <h1 className="text-4xl font-bold text-gray-800 mb-8">Vulnerabilities</h1>

        {/* Search and Filter */}
        <div className="bg-white rounded-lg shadow-md p-6 mb-8">
          <form onSubmit={handleSearch} className="mb-4">
            <div className="flex gap-2">
              <input
                type="text"
                placeholder="Search by title or description..."
                value={searchKeyword}
                onChange={(e) => setSearchKeyword(e.target.value)}
                className="flex-1 px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:border-blue-500"
              />
              <button
                type="submit"
                className="flex items-center gap-2 bg-blue-600 text-white px-6 py-2 rounded-lg hover:bg-blue-700 transition"
              >
                <Search size={20} />
                Search
              </button>
            </div>
          </form>

          {/* Filters */}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-4">
            <div>
              <label className="block text-sm font-semibold mb-2">Severity</label>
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

            <div>
              <label className="block text-sm font-semibold mb-2">Status</label>
              <select
                value={filterStatus}
                onChange={(e) => {
                  setFilterStatus(e.target.value);
                  setPage(0);
                }}
                className="w-full px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:border-blue-500"
              >
                <option value="">All Statuses</option>
                <option value="Open">Open</option>
                <option value="Verified">Verified</option>
                <option value="Resolved">Resolved</option>
                <option value="Unverified">Unverified</option>
              </select>
            </div>

            <div className="flex items-end">
              <button
                onClick={handleReset}
                className="w-full px-4 py-2 border border-gray-300 rounded-lg hover:bg-gray-50 transition"
              >
                Reset Filters
              </button>
            </div>
          </div>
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
            {/* Vulnerabilities Grid */}
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4 mb-8">
              {vulnerabilities.map((vuln) => (
                <VulnerabilityCard
                  key={vuln.id}
                  vulnerability={vuln}
                  onDelete={handleDelete}
                />
              ))}
            </div>

            {/* Pagination */}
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
          </>
        ) : (
          <div className="text-center py-12 bg-white rounded-lg border border-gray-200">
            <AlertCircle size={48} className="mx-auto text-gray-400 mb-4" />
            <p className="text-gray-600 text-lg">No vulnerabilities found</p>
          </div>
        )}
      </div>
    </div>
  );
};

