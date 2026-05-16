package org.finnexplorer.saasreview.audit;

import org.hibernate.envers.RevisionListener;

public class AuditRevisionListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionEntity) {
        AuditRevision rev = (AuditRevision) revisionEntity;

        // TODO: replace with actual security context
//        UUID userId = SecurityContextUtil.getCurrentUserId();

//        rev.setUserId(userId);
    }
}