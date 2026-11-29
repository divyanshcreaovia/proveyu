vector<vector<int>> solve(TreeNode* root) {
    vector<vector<int>> out;
    if (!root) return out;
    queue<TreeNode*> q;
    q.push(root);
    while (!q.empty()) {
        int k = q.size();
        vector<int> row;
        while (k--) {
            TreeNode* n = q.front(); q.pop();
            row.push_back(n->val);
            if (n->left) q.push(n->left);
            if (n->right) q.push(n->right);
        }
        out.push_back(row);
    }
    return out;
}
