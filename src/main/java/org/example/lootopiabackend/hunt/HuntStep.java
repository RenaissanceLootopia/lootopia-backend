package org.example.lootopiabackend.hunt;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Étape d'une chasse. Son identifiant ne change jamais, sa position si : c'est l'identifiant que les
 * participations et les tentatives (lot L3) devront référencer.
 */
@Entity
@Table(name = "hunt_step")
public class HuntStep {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "hunt_id", nullable = false, updatable = false)
    private UUID huntId;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private String title;

    private String hint;

    @Enumerated(EnumType.STRING)
    private StepType type;

    @Column(name = "expected_answer")
    private String expectedAnswer;

    protected HuntStep() {
    }

    HuntStep(UUID huntId, int position, StepRequest request) {
        this.huntId = huntId;
        this.position = position;
        update(request);
    }

    void update(StepRequest request) {
        this.title = request.title();
        this.hint = request.hint();
        this.type = request.stepType();
        this.expectedAnswer = request.expectedAnswer();
    }

    void moveTo(int position) {
        this.position = position;
    }

    /** RG-05 : une étape est complète quand elle a un indice, un type et une réponse attendue. */
    boolean isComplete() {
        return hint != null && type != null && expectedAnswer != null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getHuntId() {
        return huntId;
    }

    public int getPosition() {
        return position;
    }

    public String getTitle() {
        return title;
    }

    public String getHint() {
        return hint;
    }

    public StepType getType() {
        return type;
    }

    public String getExpectedAnswer() {
        return expectedAnswer;
    }
}
