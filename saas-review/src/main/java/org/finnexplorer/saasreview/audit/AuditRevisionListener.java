package org.finnexplorer.saasreview.audit;

import org.finnexplorer.saasreview.security.SecurityContextUtil;
import org.hibernate.envers.RevisionListener;

public class AuditRevisionListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        AuditRevision rev = (AuditRevision) revisionEntity;

        SecurityContextUtil.getCurrentUserId()
                .ifPresent(rev::setUserId);
    }
}