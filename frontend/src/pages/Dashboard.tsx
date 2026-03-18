import React, { useState, useEffect } from 'react';
import { vulnerabilityAPI, Vulnerability } from '../api/endpoints';
import { VulnerabilityCard } from '../components/VulnerabilityCard';
import { Loader, AlertCircle, Plus, Upload, Trash2, CheckCircle } from 'lucide-react';

export const Dashboard: React.FC = () => {
  const [vulnerabilities, setVulnerabilities] = useState<Vulnerability[]>([]);
  const [stats, setStats] = useState({
    critical: 0,
    high: 0,
    medium: 0,
    low: 0,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [showAddForm, setShowAddForm] = useState(false);
  const [showScanResults, setShowScanResults] = useState(false);
  const [scanResults, setScanResults] = useState<any>(null);
  const [selectedVulnerabilities, setSelectedVulnerabilities] = useState<Set<number>>(new Set());
  const [scanning, setScanning] = useState(false);

  const [formData, setFormData] = useState({
    title: '',
    cveId: '',
    description: '',
    severity: 'medium',
    status: 'Open',
    source: 'Manual',
  });

  useEffect(() => {
    fetchVulnerabilities();
  }, []);

  const fetchVulnerabilities = async () => {
    try {
      setLoading(true);
      const response = await vulnerabilityAPI.getAll(0, 5);
      setVulnerabilities(response.data.content);

      // Calculate stats
      const newStats = { critical: 0, high: 0, medium: 0, low: 0 };
      response.data.content.forEach((vuln) => {
        const severity = vuln.severity?.toLowerCase() || 'low';
        if (severity in newStats) {
          newStats[severity as keyof typeof newStats]++;
        }
      });
      setStats(newStats);
    } catch (err) {
      setError('Failed to load dashboard data');
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  const handleAddVulnerability = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await vulnerabilityAPI.create({
        ...formData,
        affectedVersions: [],
        safeVersions: [],
      });
      setSuccess('Vulnerability added successfully!');
      setFormData({
        title: '',
        cveId: '',
        description: '',
        severity: 'medium',
        status: 'Open',
        source: 'Manual',
      });
      setShowAddForm(false);
      await fetchVulnerabilities();
      setTimeout(() => setSuccess(''), 3000);
    } catch (err) {
      setError('Failed to add vulnerability');
      console.error(err);
    }
  };

  const handleDeleteVulnerability = async (id: number) => {
    if (window.confirm('Are you sure you want to delete this vulnerability?')) {
      try {
        await vulnerabilityAPI.delete(id);
        setSuccess('Vulnerability deleted successfully!');
        await fetchVulnerabilities();
        setTimeout(() => setSuccess(''), 3000);
      } catch (err) {
        setError('Failed to delete vulnerability');
        console.error(err);
      }
    }
  };

  const handlePomScan = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    try {
      setScanning(true);
      setError('');
      const response = await vulnerabilityAPI.checkVulnerabilities(file);
      setScanResults(response.data);
      setShowScanResults(true);
      setSelectedVulnerabilities(new Set());
    } catch (err) {
      setError('Failed to scan POM file');
      console.error(err);
    } finally {
      setScanning(false);
    }
  };

  const toggleVulnerabilitySelection = (index: number) => {
    const newSelected = new Set(selectedVulnerabilities);
    if (newSelected.has(index)) {
      newSelected.delete(index);
    } else {
      newSelected.add(index);
    }
    setSelectedVulnerabilities(newSelected);
  };

  const toggleSelectAll = () => {
    if (selectedVulnerabilities.size === scanResults?.results.length) {
      setSelectedVulnerabilities(new Set());
    } else {
      const newSelected = new Set<number>();
      scanResults?.results.forEach((_: any, index: number) => {
        newSelected.add(index);
      });
      setSelectedVulnerabilities(newSelected);
    }
  };

  const handleAddSelectedVulnerabilities = async () => {
    try {
      for (const index of selectedVulnerabilities) {
        const result = scanResults.results[index];
        const vulnerabilities = result.vulnerabilities || [];
        
        for (const vuln of vulnerabilities) {
          await vulnerabilityAPI.create({
            title: vuln.title,
            cveId: vuln.cveId,
            description: vuln.description,
            severity: vuln.severity || 'Unknown',
            status: vuln.status || 'Open',
            source: 'NVD',
            affectedVersions: vuln.affectedVersions || [],
            safeVersions: vuln.safeVersions || [],
          });
        }
      }
      setSuccess('Selected vulnerabilities added successfully!');
      setShowScanResults(false);
      setScanResults(null);
      setSelectedVulnerabilities(new Set());
      await fetchVulnerabilities();
      setTimeout(() => setSuccess(''), 3000);
    } catch (err) {
      setError('Failed to add selected vulnerabilities');
      console.error(err);
    }
  };

  return (
    <div className="min-h-screen bg-gray-50 py-8">
      <div className="container mx-auto px-4">
        <h1 className="text-4xl font-bold text-gray-800 mb-8">Dashboard</h1>

        {/* Success/Error Messages */}
        {success && (
          <div className="mb-4 p-4 bg-green-100 border border-green-400 text-green-700 rounded-lg flex items-center gap-2">
            <CheckCircle size={20} />
            {success}
          </div>
        )}
        {error && (
          <div className="mb-4 p-4 bg-red-100 border border-red-400 text-red-700 rounded-lg flex items-center gap-2">
            <AlertCircle size={20} />
            {error}
          </div>
        )}

        {/* Stats Grid */}
        <div className="grid grid-cols-1 md:grid-cols-4 gap-4 mb-8">
          <div className="bg-red-50 border border-red-200 rounded-lg p-6">
            <p className="text-gray-600 font-semibold">Critical</p>
            <p className="text-3xl font-bold text-red-600">{stats.critical}</p>
          </div>
          <div className="bg-orange-50 border border-orange-200 rounded-lg p-6">
            <p className="text-gray-600 font-semibold">High</p>
            <p className="text-3xl font-bold text-orange-600">{stats.high}</p>
          </div>
          <div className="bg-yellow-50 border border-yellow-200 rounded-lg p-6">
            <p className="text-gray-600 font-semibold">Medium</p>
            <p className="text-3xl font-bold text-yellow-600">{stats.medium}</p>
          </div>
          <div className="bg-green-50 border border-green-200 rounded-lg p-6">
            <p className="text-gray-600 font-semibold">Low</p>
            <p className="text-3xl font-bold text-green-600">{stats.low}</p>
          </div>
        </div>

        {/* Action Buttons */}
        <div className="flex flex-wrap gap-4 mb-8">
          <button
            onClick={() => setShowAddForm(!showAddForm)}
            className="flex items-center gap-2 bg-blue-600 text-white px-6 py-3 rounded-lg hover:bg-blue-700 transition"
          >
            <Plus size={20} />
            Add Vulnerability Manually
          </button>
          <label className="flex items-center gap-2 bg-green-600 text-white px-6 py-3 rounded-lg hover:bg-green-700 transition cursor-pointer">
            <Upload size={20} />
            Scan POM File
            <input
              type="file"
              accept=".xml"
              onChange={handlePomScan}
              disabled={scanning}
              className="hidden"
            />
          </label>
        </div>

        {/* Add Vulnerability Form */}
        {showAddForm && (
          <div className="bg-white rounded-lg border border-gray-200 p-6 mb-8">
            <h2 className="text-2xl font-bold text-gray-800 mb-4">Add Vulnerability Manually</h2>
            <form onSubmit={handleAddVulnerability} className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <input
                  type="text"
                  placeholder="Title"
                  required
                  value={formData.title}
                  onChange={(e) => setFormData({ ...formData, title: e.target.value })}
                  className="px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
                <input
                  type="text"
                  placeholder="CVE ID (e.g., CVE-2024-12345)"
                  value={formData.cveId}
                  onChange={(e) => setFormData({ ...formData, cveId: e.target.value })}
                  className="px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
              </div>
              <textarea
                placeholder="Description"
                value={formData.description}
                onChange={(e) => setFormData({ ...formData, description: e.target.value })}
                className="w-full px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
                rows={3}
              />
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <select
                  value={formData.severity}
                  onChange={(e) => setFormData({ ...formData, severity: e.target.value })}
                  className="px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
                >
                  <option value="low">Low</option>
                  <option value="medium">Medium</option>
                  <option value="high">High</option>
                  <option value="critical">Critical</option>
                </select>
                <select
                  value={formData.status}
                  onChange={(e) => setFormData({ ...formData, status: e.target.value })}
                  className="px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-blue-500"
                >
                  <option value="Open">Open</option>
                  <option value="Fixed">Fixed</option>
                  <option value="Non-fixable">Non-fixable</option>
                </select>
              </div>
              <div className="flex gap-2">
                <button
                  type="submit"
                  className="bg-blue-600 text-white px-6 py-2 rounded-lg hover:bg-blue-700 transition"
                >
                  Add Vulnerability
                </button>
                <button
                  type="button"
                  onClick={() => setShowAddForm(false)}
                  className="bg-gray-400 text-white px-6 py-2 rounded-lg hover:bg-gray-500 transition"
                >
                  Cancel
                </button>
              </div>
            </form>
          </div>
        )}

        {/* Scan Results Modal */}
        {showScanResults && scanResults && (
          <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50 p-4">
            <div className="bg-white rounded-lg max-w-2xl w-full max-h-96 overflow-y-auto">
              <div className="sticky top-0 bg-white border-b border-gray-200 p-6 flex justify-between items-center">
                <div>
                  <h2 className="text-2xl font-bold text-gray-800">Scan Results</h2>
                  <p className="text-gray-600 mt-2">
                    {scanResults.vulnerableDependencies} out of {scanResults.totalDependencies} dependencies have vulnerabilities
                  </p>
                </div>
                <button
                  onClick={() => setShowScanResults(false)}
                  className="text-gray-500 hover:text-gray-700"
                >
                  ✕
                </button>
              </div>

              <div className="p-6 space-y-4">
                {/* Select All */}
                <div className="flex items-center gap-2 pb-4 border-b border-gray-200">
                  <input
                    type="checkbox"
                    id="select-all"
                    checked={selectedVulnerabilities.size === scanResults.results.length && scanResults.results.length > 0}
                    onChange={toggleSelectAll}
                    className="w-4 h-4 text-blue-600 rounded"
                  />
                  <label htmlFor="select-all" className="font-semibold text-gray-700">
                    Select All
                  </label>
                </div>

                {/* Results List */}
                {scanResults.results.map((result: any, index: number) => (
                  <div
                    key={index}
                    className={`p-4 border rounded-lg cursor-pointer transition ${
                      selectedVulnerabilities.has(index)
                        ? 'bg-blue-50 border-blue-500'
                        : 'bg-gray-50 border-gray-200'
                    }`}
                    onClick={() => toggleVulnerabilitySelection(index)}
                  >
                    <div className="flex items-start gap-3">
                      <input
                        type="checkbox"
                        checked={selectedVulnerabilities.has(index)}
                        onChange={() => toggleVulnerabilitySelection(index)}
                        onClick={(e) => e.stopPropagation()}
                        className="w-4 h-4 text-blue-600 rounded mt-1"
                      />
                      <div className="flex-1">
                        <p className="font-semibold text-gray-800">
                          {result.artifactId} v{result.version}
                        </p>
                        {result.hasVulnerability && (
                          <>
                            <p className="text-red-600 text-sm mt-1">
                              ⚠️ {result.vulnerabilities.length} vulnerabilities found
                            </p>
                            <ul className="text-sm text-gray-600 mt-2 ml-4">
                              {result.vulnerabilities.map((vuln: any, i: number) => (
                                <li key={i}>• {vuln.cveId}: {vuln.title}</li>
                              ))}
                            </ul>
                          </>
                        )}
                        {!result.hasVulnerability && (
                          <p className="text-green-600 text-sm mt-1">✓ No vulnerabilities</p>
                        )}
                      </div>
                    </div>
                  </div>
                ))}
              </div>

              <div className="sticky bottom-0 bg-white border-t border-gray-200 p-6 flex justify-between gap-2">
                <button
                  onClick={() => setShowScanResults(false)}
                  className="bg-gray-400 text-white px-6 py-2 rounded-lg hover:bg-gray-500 transition"
                >
                  Cancel
                </button>
                <button
                  onClick={handleAddSelectedVulnerabilities}
                  disabled={selectedVulnerabilities.size === 0}
                  className="bg-blue-600 text-white px-6 py-2 rounded-lg hover:bg-blue-700 transition disabled:bg-gray-400 disabled:cursor-not-allowed"
                >
                  Add Selected ({selectedVulnerabilities.size})
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Scanning Indicator */}
        {scanning && (
          <div className="mb-8 p-4 bg-blue-100 border border-blue-400 text-blue-700 rounded-lg flex items-center gap-2">
            <Loader size={20} className="animate-spin" />
            Scanning POM file for vulnerabilities...
          </div>
        )}

        {/* Recent Vulnerabilities */}
        <div>
          <h2 className="text-2xl font-bold text-gray-800 mb-4">
            Recent Vulnerabilities
          </h2>

          {loading ? (
            <div className="flex justify-center items-center py-12">
              <Loader className="animate-spin text-blue-600" size={40} />
            </div>
          ) : vulnerabilities.length > 0 ? (
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
              {vulnerabilities.map((vuln) => (
                <div key={vuln.id} className="relative">
                  <VulnerabilityCard vulnerability={vuln} />
                  <button
                    onClick={() => handleDeleteVulnerability(vuln.id)}
                    className="absolute top-2 right-2 bg-red-600 text-white p-2 rounded hover:bg-red-700 transition"
                    title="Delete vulnerability"
                  >
                    <Trash2 size={16} />
                  </button>
                </div>
              ))}
            </div>
          ) : (
            <div className="text-center py-12 bg-white rounded-lg border border-gray-200">
              <AlertCircle size={48} className="mx-auto text-gray-400 mb-4" />
              <p className="text-gray-600 text-lg">No vulnerabilities yet</p>
              <p className="text-gray-500 text-sm">
                Create one manually or scan a POM file to get started
              </p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

