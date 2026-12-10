/*
 * <meta:header>
 *   <meta:licence>
 *     Copyright (C) 2026 University of Manchester.
 *
 *     This information is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This information is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *   </meta:licence>
 * </meta:header>
 *
 * AIMetrics: [
 *     {
 *     "timestamp": "2026-05-26T16:50:00",
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 2,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "timestamp": "2026-05-30T06:47:00",
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 12,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "timestamp": "2026-09-05T12:05:01",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.1.1-rc.2",
 *     "model": "deepseek-v4-flash",
 *     "contribution": {
 *       "value": 2,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-10-11T11:15:00/2026-10-11T11:34:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-flash",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-10-15T09:30:00/2026-10-15T09:46:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-flash",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-11-16T05:14:00/2026-11-16T05:40:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-09T06:45:00/2026-12-09T07:35:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-09T18:00:00/2026-12-09T20:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-10T11:38:00/2026-12-10T13:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     }]
 *
 */
package net.ivoa.calycopis.broker.engine.entities.offerset;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.component.AbstractEntityRepository;
import net.ivoa.calycopis.broker.engine.entities.compute.AbstractComputeReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.AbstractComputeReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.compute.simple.SimpleComputeReservation;
import net.ivoa.calycopis.broker.engine.entities.compute.simple.SimpleComputeReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.simple.SimpleComputeReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceValidator;
import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingEntry;
import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingEntryFactory;
import net.ivoa.calycopis.broker.engine.entities.session.AbstractExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.StorageReservationWindow;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.SimpleStorageReservation;
import net.ivoa.calycopis.broker.engine.entities.volume.AbstractVolumeMountValidator;
import net.ivoa.calycopis.broker.engine.functional.booking.BookingTransactionHandler;
import net.ivoa.calycopis.broker.engine.functional.booking.compute.simple.SimpleComputeOffer;
import net.ivoa.calycopis.broker.engine.functional.booking.compute.simple.SimpleComputeReservationQuery;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageOffer;
import net.ivoa.calycopis.broker.engine.functional.processing.session.SessionComponentReleaseScheduler;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageResourceCriteriaBean;
import net.ivoa.calycopis.broker.engine.functional.factory.FactoryBaseImpl;
import net.ivoa.calycopis.broker.engine.functional.platform.Platform;
import net.ivoa.calycopis.openapi.spring.model.IvoaExecutionRequest;
import net.ivoa.calycopis.openapi.spring.model.IvoaOfferSetResponse.ResultEnum;
import net.ivoa.calycopis.openapi.spring.model.IvoaSimpleExecutionSessionPhase;

/**
 *
 */
@Slf4j
public class OfferSetEntityFactoryImpl
    extends FactoryBaseImpl
    implements OfferSetEntityFactory
    {

    private final Platform platform;
    private final OfferSetRequestParser offersetRequestParser;
    
    private final AbstractEntityRepository<OfferSetEntity> offersetRepository;

    private final ProfilingEntryFactory profilingEntryFactory;

    private final BookingTransactionHandler bookingTransactionHandler;

    /**
     * Public constructor used by our Platform.
     * 
     */
    public OfferSetEntityFactoryImpl(
        final Platform platform,
        final AbstractEntityRepository<OfferSetEntity> offersetRepository,
        final OfferSetRequestParser offersetParser,
        final ProfilingEntryFactory profilingEntryFactory,
        final BookingTransactionHandler bookingTransactionHandler
        ){
        super();
        this.platform = platform;
        this.offersetRepository = offersetRepository;
        this.offersetRequestParser = offersetParser;
        this.profilingEntryFactory = profilingEntryFactory;
        this.bookingTransactionHandler = bookingTransactionHandler;
        }

    @Override
    public Optional<OfferSetEntity> select(final UUID uuid)
		{
		return this.offersetRepository.findById(
            uuid
            ); 
		}

    @Override
    public OfferSetEntity create(final IvoaExecutionRequest offersetRequest, final IdentityEntity identity)
    	{
        //
        // Validate the request. 
        OfferSetRequestParserContext offersetContext = offersetRequestParser.stageOne(
            platform,
            offersetRequest,
            identity
            );
        //
        // Create the OfferSetEntity from the context.
        return this.create(
            offersetContext,
            0
            );
    	}

    @Override
    public SimpleExecutionSessionEntity direct(final IvoaExecutionRequest executionRequest, final IdentityEntity identity)
        {
        //
        // Validate the request.
        OfferSetRequestParserContext offersetContext = offersetRequestParser.stageOne(
            platform,
            executionRequest,
            identity
            );

        //
        // If the request is valid, create a new OfferSetEntity and return the first offer.
        if (offersetContext.valid())
            {
            OfferSetEntity offerSetEntity = this.create(
                offersetContext,
                1
                );
            //
            // If the OfferSetEntity is valid.
            if (offerSetEntity.getResult() == ResultEnum.YES)
                {
                //
                // If the OfferSetEntity has at least one offer.
                Iterator<AbstractExecutionSessionEntity> offers = offerSetEntity.getOfferEntities().iterator();
                if (offers.hasNext())
                    {
                    // TODO Get rid of the nasty class casts.
                    SimpleExecutionSessionEntity offer = (SimpleExecutionSessionEntity) offers.next();
                    //
                    // Set the phase to ACCEPTED and schedule a PrepareSessionRequest for the offer.
                    offer.setPhase(
                        IvoaSimpleExecutionSessionPhase.ACCEPTED
                        );
                    platform.getProcessingRequestFactory().getSessionProcessingRequestFactory().createPrepareSessionRequest(
                        offer
                        );
                    return offer;
                    }
                }
            }
        //
        // If the request is not valid, return a FAILED ExecutionSessionEntity. 
        SimpleExecutionSessionEntity failed = new SimpleExecutionSessionEntity();
        failed.setPhase(
            IvoaSimpleExecutionSessionPhase.FAILED
            );
        failed.claimMessages(
            offersetContext.getMessages()
            );
        return failed;
        }

    protected OfferSetEntity create(final OfferSetRequestParserContext offersetContext, int offerCount)
        {
        //
        // Start profiling this method.
        ProfilingEntry profiling = profilingEntryFactory.create(
            this.getClass().getName(),
            "create"
            );
        //
        // Create a new OfferSetEntity and save it before the provisional
        // sessions reference it.
        OfferSetEntity offersetEntity = new OfferSetEntity(
            null,
            null,
            Instant.now(),
            Instant.now().plusSeconds(
                this.platform.getSessionTimingSettings().getExpiredTimeoutSeconds()
                ),
            offersetContext.getOwner()
            );
        offersetEntity.setResult(
            ResultEnum.NO
            );
        this.offersetRepository.save(
            offersetEntity
            );
        offersetEntity.addProfilingEntry(
            profiling
            );

        if (offersetContext.valid())
            {
            log.debug(
                "Provisional compute transaction start [{}]",
                offersetEntity.getUuid()
                );
            List<Candidate> candidates = this.bookingTransactionHandler.book(
                SimpleComputeReservation.KIND_DISCRIMINATOR.toString(),
                () -> this.provisionalCompute(
                    offersetEntity,
                    offersetContext,
                    offerCount
                    )
                );
            log.debug(
                "Provisional compute transaction complete [{}][{}]",
                offersetEntity.getUuid(),
                candidates.size()
                );

            if (!offersetContext.getStorageValidatorResults().isEmpty())
                {
                log.debug(
                    "Provisional storage transaction start [{}]",
                    offersetEntity.getUuid()
                    );
                this.bookingTransactionHandler.book(
                    SimpleStorageReservation.KIND_DISCRIMINATOR.toString(),
                    () -> this.provisionalStorage(
                        offersetEntity,
                        offersetContext,
                        candidates
                        )
                    );
                log.debug(
                    "Provisional storage transaction complete [{}]",
                    offersetEntity.getUuid()
                    );
                }

            log.debug(
                "Confirmation transaction start [{}]",
                offersetEntity.getUuid()
                );
            this.bookingTransactionHandler.book(
                "urn:calycopis:offerset-confirmation",
                () -> this.confirm(
                    offersetEntity,
                    offersetContext,
                    candidates,
                    offerCount
                    )
                );
            log.debug(
                "Confirmation transaction complete [{}][{}]",
                offersetEntity.getUuid(),
                offersetEntity.getResult()
                );
            }
        else {
            offersetEntity.claimMessages(
                offersetContext.getMessages()
                );
            }

        profiling.end();
        for (ProfilingEntry entry : offersetEntity.getProfilingEntries())
            {
            Duration duration = null;
            if (entry.getEndTime() != null)
                {
                duration = Duration.between(
                    entry.getStartTime(),
                    entry.getEndTime()
                    );
                }
            log.debug(
                "Profiling [{}][{}][{}][{}]",
                entry.getClassName(),
                entry.getMethodName(),
                entry.getStartTime(),
                duration
                );
            }
        return this.offersetRepository.save(
            offersetEntity
            );
        }

    /**
     * One provisional compute candidate.
     *
     */
    private static class Candidate
        {
        private SimpleExecutionSessionEntity session;
        private final SimpleComputeOffer computeOffer;
        private boolean complete = true;

        private Candidate(
            final SimpleExecutionSessionEntity session,
            final SimpleComputeOffer computeOffer
            ){
            this.session = session;
            this.computeOffer = computeOffer;
            }
        }

    /**
     * Generate compute offers and commit their candidate sessions.
     *
     */
    private List<Candidate> provisionalCompute(
        final OfferSetEntity offersetEntity,
        final OfferSetRequestParserContext offersetContext,
        final int offerCount
        ){
        Iterable<SimpleComputeOffer> computeOffers = this.platform.getComputeOfferFactory().generate(
            offersetContext,
            offerCount,
            offersetEntity
            );
        List<Candidate> candidates = new ArrayList<Candidate>();
        for (SimpleComputeOffer computeOffer : computeOffers)
            {
            SimpleExecutionSessionEntity session = this.platform.getExecutionSessionEntityFactory().create(
                offersetEntity,
                offersetContext,
                computeOffer
                );
            //
            // Every provisional candidate must have an expiry request before
            // later entity builds can fail. A storage-stage failure leaves this
            // request in place, and the rejected session is no longer OFFERED.
            //
            this.platform.getProcessingRequestFactory().getSessionProcessingRequestFactory().createExpireSessionRequest(
                session
                );
            session.setExecutable(
                offersetContext.getExecutableResult().build(
                    session
                    )
                );

            AbstractComputeReservationEntity computeReservation = null;
            for (AbstractComputeReservationValidator.Result result : offersetContext.getComputeValidatorResults())
                {
                computeReservation = ((SimpleComputeReservationValidator.Result) result).build(
                    session,
                    computeOffer
                    );
                }
            this.platform.populateCostsAndMetrics(
                session,
                computeReservation,
                offersetContext
                );
            candidates.add(
                new Candidate(
                    session,
                    computeOffer
                    )
                );
            }
        this.offersetRepository.save(
            offersetEntity
            );
        this.offersetRepository.flush();
        return candidates;
        }

    /**
     * Book every storage result for every candidate in the storage transaction.
     *
     */
    private Boolean provisionalStorage(
        final OfferSetEntity offersetEntity,
        final OfferSetRequestParserContext offersetContext,
        final List<Candidate> candidates
        ){
        for (Candidate candidate : candidates)
            {
            if (!candidate.complete)
                {
                continue;
                }
            //
            // The candidate session was loaded in the compute transaction.
            // Re-read it in this transaction and only book storage for a session
            // that is still OFFERED. An expiry that ran between the stages must
            // not get a storage reservation.
            //
            Optional<SimpleExecutionSessionEntity> current = this.platform.getExecutionSessionEntityFactory().refresh(
                candidate.session.getUuid()
                );
            if (current.isEmpty() || current.get().getPhase() != IvoaSimpleExecutionSessionPhase.OFFERED)
                {
                candidate.complete = false;
                log.debug(
                    "Skipping storage for non-OFFERED candidate session [{}]",
                    candidate.session.getUuid()
                    );
                continue;
                }
            candidate.session = current.get();
            try {
                for (AbstractStorageReservationValidator.Result result : offersetContext.getStorageValidatorResults())
                    {
                    this.bookStorage(
                        offersetEntity,
                        offersetContext,
                        candidate,
                        result
                        );
                    if (!candidate.complete)
                        {
                        break;
                        }
                    }
                }
            catch (RuntimeException ouch)
                {
                this.reject(
                    offersetContext,
                    candidate,
                    "urn:storage-booking-error",
                    "Storage booking failed [" + ouch.getMessage() + "]."
                    );
                }

            if (candidate.complete)
                {
                try {
                    for (AbstractDataResourceValidator.Result result : offersetContext.getDataValidatorResults())
                        {
                        result.build(
                            candidate.session
                            );
                        }
                    AbstractComputeReservationEntity compute = candidate.session.getComputeReservation();
                    if (compute instanceof SimpleComputeReservationEntity simpleCompute)
                        {
                        for (AbstractVolumeMountValidator.Result result : offersetContext.getVolumeValidatorResults())
                            {
                            result.build(
                                simpleCompute
                                );
                            }
                        }
                    this.platform.getExecutionSessionEntityFactory().save(
                        candidate.session
                        );
                    }
                catch (RuntimeException ouch)
                    {
                    this.reject(
                        offersetContext,
                        candidate,
                        "urn:storage-booking-error",
                        "Building the candidate resources failed [" + ouch.getMessage() + "]."
                        );
                    }
                }
            }
        this.offersetRepository.save(
            offersetEntity
            );
        this.offersetRepository.flush();
        return Boolean.TRUE;
        }

    /**
     * Ask enabled pools of one class for one storage offer and build the
     * reservation from the first offer.
     *
     */
    private void bookStorage(
        final OfferSetEntity offersetEntity,
        final OfferSetRequestParserContext offersetContext,
        final Candidate candidate,
        final AbstractStorageReservationValidator.Result result
        ){
        StorageReservationWindow window = StorageReservationWindow.of(
            candidate.session.getComputeReservation(),
            result
            );
        SimpleStorageResourceCriteriaBean criteria = new SimpleStorageResourceCriteriaBean(
            offersetContext,
            result,
            1,
            window.getInterval()
            );
        List<net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity> pools =
            this.platform.getStorageResourcePoolFactory().listEnabled(
                result.getStorageClass()
                );
        if (pools.isEmpty())
            {
            this.reject(
                offersetContext,
                candidate,
                "urn:no-enabled-storage-pool",
                "No enabled storage pool for class [" + result.getStorageClass() + "]."
                );
            return;
            }
        SimpleStorageOffer selected = null;
        for (net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity pool : pools)
            {
            Iterator<SimpleStorageOffer> offers = this.platform.getStorageOfferFactory().generate(
                criteria,
                pool,
                offersetEntity
                ).iterator();
            if (offers.hasNext())
                {
                selected = offers.next();
                break;
                }
            }
        if (selected == null)
            {
            this.reject(
                offersetContext,
                candidate,
                "urn:storage-capacity-unavailable",
                "No storage pool of class [" + result.getStorageClass() + "] had capacity for the required window."
                );
            return;
            }
        result.build(
            candidate.session,
            selected
            );
        }

    /**
     * Mark a candidate rejected and record one reason.
     *
     */
    private void reject(
        final OfferSetRequestParserContext offersetContext,
        final Candidate candidate,
        final String type,
        final String message
        ){
        candidate.complete = false;
        Optional<SimpleExecutionSessionEntity> current = this.platform.getExecutionSessionEntityFactory().refresh(
            candidate.session.getUuid()
            );
        if (current.isEmpty())
            {
            log.warn(
                "Candidate session disappeared before rejection [{}][{}]",
                candidate.session.getUuid(),
                type
                );
            offersetContext.addInfo(
                type,
                message
                );
            return;
            }
        candidate.session = current.get();
        boolean rejected = false;
        if (candidate.session.getPhase() == IvoaSimpleExecutionSessionPhase.OFFERED)
            {
            log.debug(
                "Rejecting candidate session [{}][{}]",
                candidate.session.getUuid(),
                type
                );
            candidate.session.setPhase(
                IvoaSimpleExecutionSessionPhase.REJECTED
                );
            rejected = true;
            }
        if (rejected)
            {
            this.platform.getExecutionSessionEntityFactory().save(
                candidate.session
                );
            SessionComponentReleaseScheduler.schedule(
                this.platform,
                candidate.session
                );
            }
        offersetContext.addInfo(
            type,
            message
            );
        }

    /**
     * Confirm the complete candidates in a separate transaction.
     *
     */
    private OfferSetEntity confirm(
        final OfferSetEntity offersetEntity,
        final OfferSetRequestParserContext offersetContext,
        final List<Candidate> candidates,
        final int offerCount
        ){
        List<Candidate> complete = new ArrayList<Candidate>();
        for (Candidate candidate : candidates)
            {
            if (!candidate.complete)
                {
                continue;
                }
            //
            // Re-read the session in the confirmation transaction. A candidate
            // that expired or was rejected after the compute transaction must
            // not be selected.
            //
            Optional<SimpleExecutionSessionEntity> current = this.platform.getExecutionSessionEntityFactory().refresh(
                candidate.session.getUuid()
                );
            if (current.isEmpty() || current.get().getPhase() != IvoaSimpleExecutionSessionPhase.OFFERED)
                {
                candidate.complete = false;
                log.debug(
                    "Skipping confirmation for non-OFFERED candidate session [{}]",
                    candidate.session.getUuid()
                    );
                continue;
                }
            candidate.session = current.get();
            complete.add(
                candidate
                );
            }
        complete.sort(
            Comparator.comparing(
                (Candidate candidate) -> candidate.computeOffer.getOfferStartInstant()
                ).thenComparing(
                    candidate -> candidate.session.getName(),
                    Comparator.nullsLast(
                        String::compareTo
                        )
                ).thenComparing(
                    candidate -> candidate.session.getUuid()
                )
            );

        int limit = offerCount;
        if (limit <= 0)
            {
            limit = SimpleComputeReservationQuery.QUERY_LIMIT;
            }
        int selected = 0;
        for (Candidate candidate : complete)
            {
            if (selected < limit)
                {
                selected++;
                }
            else {
                this.reject(
                    offersetContext,
                    candidate,
                    "urn:offerset-limit",
                    "The candidate was not selected within the request limit."
                    );
                }
            }
        if (selected > 0)
            {
            offersetEntity.setResult(
                ResultEnum.YES
                );
            }
        else {
            offersetEntity.setResult(
                ResultEnum.NO
                );
            }
        offersetEntity.claimMessages(
            offersetContext.getMessages()
            );
        return this.offersetRepository.save(
            offersetEntity
            );
        }

    }

