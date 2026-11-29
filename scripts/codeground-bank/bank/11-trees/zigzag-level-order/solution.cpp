vector<vector<int>> solve(TreeNode* root) {
    vector<vector<int>> res;
    if (!root) return res;
    deque<TreeNode*> dq{root};
    bool ltr = true;
    while (!dq.empty()) {
        int sz = dq.size();
        vector<int> row;
        for (int i = 0; i < sz; i++) {
            if (ltr) {                      // take from the front, push children (left, right) at the back
                TreeNode* n = dq.front(); dq.pop_front();
                row.push_back(n->val);
                if (n->left) dq.push_back(n->left);
                if (n->right) dq.push_back(n->right);
            } else {                        // take from the back, push children (right, left) at the front
                TreeNode* n = dq.back(); dq.pop_back();
                row.push_back(n->val);
                if (n->right) dq.push_front(n->right);
                if (n->left) dq.push_front(n->left);
            }
        }
        res.push_back(row);
        ltr = !ltr;
    }
    return res;
}
