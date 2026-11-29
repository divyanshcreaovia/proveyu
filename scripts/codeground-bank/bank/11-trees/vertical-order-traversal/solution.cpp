map<int, vector<pair<int, int>>> cols;

void walk(TreeNode* node, int row, int col) {
    if (!node) return;
    cols[col].push_back({row, node->val});
    walk(node->left, row + 1, col - 1);
    walk(node->right, row + 1, col + 1);
}

vector<vector<int>> solve(TreeNode* root) {
    cols.clear();
    walk(root, 0, 0);
    vector<vector<int>> out;
    for (auto& kv : cols) {
        sort(kv.second.begin(), kv.second.end());
        vector<int> vals;
        for (auto& rv : kv.second) vals.push_back(rv.second);
        out.push_back(vals);
    }
    return out;
}
