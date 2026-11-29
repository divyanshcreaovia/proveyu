int solve(TreeNode* root) {
    if (!root) return 0;
    long long best = 0;
    vector<pair<TreeNode*, long long>> level{{root, 0}};
    while (!level.empty()) {
        long long base = level.front().second;
        best = max(best, level.back().second - base + 1);
        vector<pair<TreeNode*, long long>> nxt;
        for (auto& e : level) {
            long long p = e.second - base;   // < 2^31, so children positions fit in 64 bits
            if (e.first->left) nxt.push_back({e.first->left, 2 * p});
            if (e.first->right) nxt.push_back({e.first->right, 2 * p + 1});
        }
        level.swap(nxt);
    }
    return (int)best;
}
